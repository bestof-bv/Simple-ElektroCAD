package com.simpleelektrocad.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simpleelektrocad.app.ai.AiEngine
import com.simpleelektrocad.core.ai.DescLine
import com.simpleelektrocad.core.ai.DescSource
import com.simpleelektrocad.core.ai.Description
import com.simpleelektrocad.core.ai.DescriptionEntry
import com.simpleelektrocad.core.ai.LineStatus
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.NamedBoard
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.CableSettings
import com.simpleelektrocad.core.model.PlanLayer
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.duplicate
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.remove
import com.simpleelektrocad.core.model.shift
import com.simpleelektrocad.core.model.update
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.CheckProfile
import com.simpleelektrocad.core.model.PlanRoom
import com.simpleelektrocad.core.model.PlanOpening
import com.simpleelektrocad.core.model.Plans
import com.simpleelektrocad.core.model.PlanObject
import com.simpleelektrocad.core.model.PlanTarget
import com.simpleelektrocad.core.model.PlanUnderlay
import com.simpleelektrocad.core.model.Underlays
import com.simpleelektrocad.core.model.Sources
import com.simpleelektrocad.core.model.CircuitLines
import com.simpleelektrocad.core.io.DxfReader
import com.simpleelektrocad.core.model.ObjectPreset
import com.simpleelektrocad.core.model.Drop
import com.simpleelektrocad.core.model.Moves
import com.simpleelektrocad.core.rules.Finding
import com.simpleelektrocad.core.rules.RuleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.I18n
import com.simpleelektrocad.core.i18n.Lang
import com.simpleelektrocad.core.model.Switching
import com.simpleelektrocad.core.update.Updates
import com.simpleelektrocad.core.pro.ProClient
import com.simpleelektrocad.core.pro.ProConfig
import com.simpleelektrocad.core.pro.ProException
import com.simpleelektrocad.core.pro.ProSession
import com.simpleelektrocad.core.pro.ProStatus

/**
 * @param dataDir where project.json lives
 * @param newEngine Claude through the PRO server (main app, desktop) or Gemini Nano (Nano app);
 *   gets a supplier of the PRO access token, which is the "API key" of the PRO AI proxy
 * @param proConfig where the PRO server is; AI works only with an active PRO subscription
 */
class AppViewModel(
    dataDir: File,
    private val prefs: Settings,
    proConfig: ProConfig = ProConfig.default,
    newEngine: (token: () -> String) -> AiEngine,
) : ViewModel() {

    // the interface language comes first: the texts made below (findings, examples) use it
    private val _lang = MutableStateFlow((Lang.of(prefs.getString("lang")) ?: Lang.system()).also { I18n.lang = it })
    val lang: StateFlow<Lang> = _lang.asStateFlow()
    fun setLang(l: Lang) { I18n.lang = l; prefs.putString("lang", l.code); _lang.value = l }

    private val file = File(dataDir, "project.json")

    private val _project = MutableStateFlow(load())
    val project: StateFlow<Project> = _project.asStateFlow()

    val findings: StateFlow<List<Finding>> = combine(_project, _lang) { p, _ -> RuleEngine.check(p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RuleEngine.check(_project.value))

    val calcs: StateFlow<List<Calculations.CircuitCalc>> = _project
        .map { Calculations.analyze(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Calculations.analyze(_project.value))

    /** true = EPLAN sheets, false = compact overview. */
    private val _eplan = MutableStateFlow(prefs.getBoolean("eplan", true))
    val eplan: StateFlow<Boolean> = _eplan.asStateFlow()
    fun setEplan(v: Boolean) { _eplan.value = v; prefs.putBoolean("eplan", v) }

    /** The sheet of the open tab as it is printed (nothing selected), for the SVG export; null on the tabs without a drawing. */
    var currentSheet: (() -> com.simpleelektrocad.core.render.Drawing)? = null

    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected.asStateFlow()

    private val undoStack = ArrayDeque<Project>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    data class AiState(val busy: Boolean = false, val message: String = "", val isError: Boolean = false)
    private val _ai = MutableStateFlow(AiState())
    val ai: StateFlow<AiState> = _ai.asStateFlow()

    // ------------------------------------------------------------------ updates

    private val _update = MutableStateFlow<Updates.Release?>(null)
    /** A newer release than the installed one, while its dialog is open. */
    val update: StateFlow<Updates.Release?> = _update.asStateFlow()
    fun dismissUpdate(skip: Boolean = false) {
        if (skip) _update.value?.let { prefs.putString("update_skip", it.version) }
        _update.value = null
    }

    /**
     * Looks for a newer release on GitHub. Automatic checks run at most once a day and keep quiet about errors and
     * skipped versions; [onMessage] gets the answer of a check the user asked for.
     */
    fun checkUpdates(current: String, manual: Boolean, onMessage: (String) -> Unit = {}) {
        val now = System.currentTimeMillis()
        if (!manual) {
            val last = prefs.getString("update_checked").toLongOrNull() ?: 0L
            if (now - last < 24 * 3600_000L || Updates.numbers(current) == null) return
        }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Updates.fetch() } }
            prefs.putString("update_checked", now.toString())
            r.onSuccess { rel ->
                when {
                    Updates.isNewer(rel.version, current) && (manual || prefs.getString("update_skip") != rel.version) -> _update.value = rel
                    manual -> onMessage(tr("Установлена последняя версия ({0})", current))
                }
            }.onFailure { if (manual) onMessage(tr("Не удалось проверить обновления: {0}", it.message ?: it.javaClass.simpleName)) }
        }
    }

    // ------------------------------------------------------------------ persistence

    private fun load(): Project = runCatching { Switching.tidy(ProjectJson.decode(file.readText())) }.getOrElse { Project() }

    /** One write at a time: a project with a plan under it is megabytes, and two writes at once would spoil the file. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val writer = Dispatchers.IO.limitedParallelism(1)
    private val next = java.util.concurrent.atomic.AtomicReference<Project?>(null)

    private fun save(p: Project) {
        next.set(p)
        viewModelScope.launch(writer) {
            // only the newest version; it replaces the file when it is complete, so a stopped app leaves the old one whole
            val newest = next.getAndSet(null) ?: return@launch
            runCatching {
                val part = File(file.parentFile, "${file.name}.part")
                part.writeText(ProjectJson.encode(newest))
                java.nio.file.Files.move(part.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    /** Project before the current run of schema edits: their changes are gathered in one description entry. */
    private var changeBase: Project? = null
    private var changeAt = 0L

    /**
     * @param record write what the edit changed (points per room) into the description log; off when the edit
     * itself comes from the description.
     */
    private fun commit(p0: Project, record: Boolean = true) {
        // plan items of blocks deleted in the tree disappear with them
        var p = Switching.tidy(Plans.prune(p0))
        if (record) p = withSchemaChanges(_project.value, p)
        undoStack.addLast(_project.value)
        while (undoStack.size > 50) undoStack.removeFirst()
        _canUndo.value = true
        _project.value = p
        save(p)
    }

    /** Applies an id-based tree edit to every supply tree (the edit is a no-op where the id is absent). */
    private fun editRoot(f: (Block) -> Block) {
        val p = _project.value
        val n = p.mapRoots(f)
        if (n != p) commit(n)
    }

    /** Adds (or updates) the description entry that lists what schema edits changed since [changeBase]. */
    private fun withSchemaChanges(old: Project, p: Project): Project {
        val now = System.currentTimeMillis()
        val log = p.descriptionLog
        val base = changeBase
        val continuing = base != null && log.lastOrNull()?.source == DescSource.SCHEMA && now - changeAt < 120_000
        val lines = Description.changes(if (continuing) base!! else old, p)
        val kept = if (continuing) log.dropLast(1) else log
        if (lines.isEmpty()) {
            if (continuing) changeBase = null
            return if (continuing) p.copy(descriptionLog = kept) else p
        }
        if (!continuing) changeBase = old
        changeAt = now
        return p.copy(descriptionLog = (kept + DescriptionEntry(DescSource.SCHEMA, lines = lines, time = now)).takeLast(100))
    }

    /** Width of a device on the DIN rail (null = the standard one of its type). */
    fun setModules(id: String, modules: Int?) = edit(id) { it.copy(modules = modules?.coerceIn(1, 36)) }

    /** Change of the front view of a board (bordaanzicht). */
    fun editBoardView(f: (Project) -> Project) {
        val p = _project.value
        val n = f(p)
        if (n != p) commit(n, record = false)
    }

    fun clearDescriptionLog() = commit(_project.value.copy(descriptionLog = emptyList()), record = false)

    fun undo() {
        changeBase = null
        val prev = undoStack.removeLastOrNull() ?: return
        _canUndo.value = undoStack.isNotEmpty()
        _project.value = prev
        save(prev)
    }

    // ------------------------------------------------------------------ editing

    fun select(id: String?) { _selected.value = id }

    fun selectedBlock(): Block? = _selected.value?.let { _project.value.findBlock(it) }

    fun addChild(parentId: String, type: BlockType) = addChild(parentId, com.simpleelektrocad.core.model.Variant(type))

    /** Adds a new block for a picker choice (a socket with its outlets, …) below [parentId]. */
    fun addChild(parentId: String, variant: com.simpleelektrocad.core.model.Variant) {
        val kit = variant.kit
        if (kit != null) {
            // a ready-made group with its own RCD goes beside the main RCD of the board, wherever it was asked for
            val root = _project.value.rootOf(parentId) ?: return
            val (n, added) = com.simpleelektrocad.core.model.Macros.insertKit(root, parentId, kit)
            commit(_project.value.mapRoot(root.id) { n })
            _selected.value = added.id
            return
        }
        val b = variant.create()
        editRoot { if (it.find(parentId) == null) it else Switching.add(it, parentId, b) }
        _selected.value = b.id
    }

    /** Another type for a device: an ordinary switch becomes a two-way one and finds its partner, a light becomes a wall light, … */
    fun setType(id: String, type: BlockType) = editRoot { if (it.find(id) == null) it else Switching.setType(it, id, type) }

    /** The same for one point on the plan. */
    fun setItemType(levelId: String, itemId: String, type: BlockType) {
        val n = Switching.setItemType(_project.value, levelId, itemId, type)
        if (n != _project.value) commit(n)
    }

    fun updateBlock(b: Block) = editRoot { root0 -> (if (root0.find(b.id) == null) root0 else Switching.setType(root0, b.id, b.type)).update(b.id) { old -> Sources.edited(old, b).copy(children = old.children) } }

    fun delete(id: String) {
        val p = _project.value
        if (id == p.root.id) return
        if (p.extraBoards.any { it.root.id == id }) commit(p.copy(extraBoards = p.extraBoards.filter { it.root.id != id }))
        else editRoot { if (it.find(id) == null) it else Switching.delete(it, id) }
        if (_selected.value == id) _selected.value = null
    }

    fun shift(id: String, delta: Int) = editRoot { it.shift(id, delta) }

    /** Drag and drop in the tree: [id] before, into or after [targetId], also onto another board; false when not allowed. */
    fun moveBlock(id: String, targetId: String, where: Drop): Boolean {
        val p = _project.value
        val n = Moves.move(p, id, targetId, where)
        if (n == p) return false
        commit(n)
        return true
    }
    fun duplicate(id: String) = editRoot { it.duplicate(id) }

    fun updateProjectInfo(p: Project) = commit(p.copy(root = _project.value.root, extraBoards = _project.value.extraBoards))

    // ------------------------------------------------------------------ several boards

    /** Sub-board fed by a new feeder breaker on board [boardId]. */
    fun addSubBoard(boardId: String, name: String, poles: Int, ampere: Int) {
        val p = _project.value
        val r = p.rootOf(boardId) ?: return
        val n = p.mapRoot(r.id) { Boards.addSubBoard(it, boardId, name, poles, ampere) }
        commit(n)
        _selected.value = Boards.all(n).map { it.second }.lastOrNull { it.type == BlockType.VERDEELBORD && it.label == name.ifBlank { "Onderverdeelbord" } }?.id
    }

    /** Separate board with its own supply (own meter). */
    fun addSupply(name: String, poles: Int, ampere: Int) {
        val p = _project.value
        val b = Boards.newSupply(name, poles, ampere)
        commit(p.copy(extraBoards = p.extraBoards + b))
        _selected.value = b.root.id
    }

    fun renameBoard(id: String, name: String) {
        val p = _project.value
        when {
            id == p.root.id -> commit(p.copy(name = name))
            p.extraBoards.any { it.root.id == id } -> commit(p.copy(extraBoards = p.extraBoards.map { if (it.root.id == id) it.copy(name = name) else it }))
            else -> editRoot { r -> r.update(id) { it.copy(label = name) } }
        }
    }

    fun loadExample(i: Int) {
        val ex = Examples.all.getOrNull(i) ?: return
        commit(ex.build(), record = false); _selected.value = null
        _ai.value = AiState(message = tr("Загружен пример: {0}", ex.title))
    }

    // ------------------------------------------------------------------ quick edits ("на лету")

    private fun edit(id: String, f: (Block) -> Block) = editRoot { it.update(id, f) }

    private fun <T : Comparable<T>> step(list: List<T>, cur: T?, d: Int): T? {
        if (cur == null) return list.firstOrNull()
        val sorted = list.sorted()
        val i = sorted.indexOfFirst { it >= cur }.let { if (it < 0) sorted.lastIndex else it }
        val j = if (sorted.getOrNull(i) == cur) i + d else if (d > 0) i else i - 1
        return sorted.getOrNull(j.coerceIn(0, sorted.lastIndex))
    }

    fun stepAmpere(id: String, d: Int) = edit(id) { b ->
        val list = if (b.type == BlockType.DIFFERENTIEEL) Standards.standardRcdAmpere else Standards.standardBreakers
        b.copy(ampere = step(list, b.ampere, d))
    }

    fun stepSection(id: String, d: Int) = edit(id) { b -> b.copy(cableSection = step(Standards.maxAmpereForSection.keys.toList(), b.cableSection, d)) }

    fun stepCount(id: String, d: Int) = edit(id) { b -> b.copy(count = (b.count + d).coerceIn(1, 99)) }

    /** Panels in a string; the inverter and the current of the circuit follow. */
    fun stepPanels(id: String, d: Int) = edit(id) { b -> Sources.withPanels(b, ((b.panels ?: 0) + d).coerceIn(1, 60)) }

    /** 1P → 1P+N → 2P → 3P → 4P for a breaker, 2P → 3P → 4P for the other devices. */
    fun cyclePoles(id: String) = edit(id) { b ->
        if (b.type == BlockType.AUTOMAAT) when {
            // 1P → 1P+N (compact) → 2P → 3P → 4P → 1P
            b.poles == 1 -> b.copy(poles = 2, modules = 1, cableCores = null)
            b.isCompact1PN -> b.copy(modules = null, cableCores = null)
            b.poles >= 4 -> b.copy(poles = 1, modules = null, cableCores = null)
            else -> b.copy(poles = b.poles + 1, cableCores = null)
        } else b.copy(poles = when (b.poles) { 2 -> 3; 3 -> 4; else -> 2 }, cableCores = null)
    }

    fun cycleCurve(id: String) = edit(id) { b -> b.copy(curve = when (b.effectiveCurve) { "B" -> "C"; "C" -> "D"; else -> "B" }) }

    fun cycleSensitivity(id: String) = edit(id) { b -> b.copy(sensitivityMa = when (b.sensitivityMa) { 30 -> 100; 100 -> 300; else -> 30 }) }

    fun setLength(id: String, m: Double?) = edit(id) { b -> b.copy(cableLengthM = m?.takeIf { it > 0 }) }

    fun newProject() {
        commit(Project(), record = false)
        _selected.value = null
    }

    fun importJson(text: String): Boolean = runCatching {
        commit(ProjectJson.decode(text), record = false); _selected.value = null
    }.isSuccess

    fun exportJson(): String = ProjectJson.encode(_project.value)

    // ------------------------------------------------------------------ AI: rules

    fun applyFix(f: Finding) {
        val fix = f.fix ?: return
        val p = _project.value
        val rootId = f.rootId ?: p.root.id
        val n = p.mapRoot(rootId, fix.apply)
        if (n != p) commit(n)
    }

    fun autoFixAll() {
        val p = _project.value
        val n = p.mapRoots { RuleEngine.autoFix(p, it) }
        if (n != p) commit(n)
    }

    // ------------------------------------------------------------------ check profile

    fun setProfile(c: CheckProfile) {
        val p = _project.value
        val n = p.copy(checks = c.sanitized())
        if (n != p) commit(n)
    }

    fun importProfile(text: String): Boolean = runCatching { setProfile(CheckProfile.fromJson(text)) }.isSuccess

    fun exportProfile(): String = CheckProfile.toJson(_project.value.checks)

    // ------------------------------------------------------------------ floor plan (situatieschema)

    /** Adds a level and returns its id. */
    fun addLevel(name: String): String {
        val n = Plans.addLevel(_project.value, name)
        commit(n)
        return n.plan.levels.last().id
    }

    fun renameLevel(id: String, name: String) = commit(Plans.renameLevel(_project.value, id, name))

    fun removeLevel(id: String) = commit(Plans.removeLevel(_project.value, id))

    fun addRoom(levelId: String, name: String, w: Double, h: Double, openings: List<PlanOpening> = emptyList()) {
        val (n, room) = Plans.addRoom(_project.value, levelId, name, w, h)
        if (room != null) commit(if (openings.isEmpty()) n else Plans.updateRoom(n, levelId, room.copy(openings = openings.map { it.fitted(room) })))
    }

    fun updateRoom(levelId: String, room: PlanRoom) = commit(Plans.updateRoom(_project.value, levelId, room))

    fun removeRoom(levelId: String, roomId: String) = commit(Plans.removeRoom(_project.value, levelId, roomId))

    /** Places a device; returns false when it cannot be placed there (an intermediate switch without a two-way switch). */
    fun placeItem(levelId: String, circuitId: String, type: BlockType, x: Double, y: Double, free: Boolean = false): Boolean {
        val (n, item) = Plans.place(_project.value, levelId, circuitId, type, x, y, free)
        if (item == null) return false
        commit(n)
        return true
    }

    fun removeItem(levelId: String, itemId: String) = commit(Plans.removeItem(_project.value, levelId, itemId))

    fun moveItem(levelId: String, itemId: String, x: Double, y: Double) = commit(Plans.moveItem(_project.value, levelId, itemId, x, y))

    /**
     * Places a device on a circuit, or on a group (RCD) with a new circuit for it (macro). Returns the circuit the
     * device is on, null when it could not be placed.
     */
    fun placeOn(levelId: String, parentId: String, type: BlockType, x: Double, y: Double, free: Boolean = false): String? =
        placeOn(levelId, parentId, com.simpleelektrocad.core.model.Variant(type), x, y, free)

    /** Places a new point for a picker choice; a double socket is one point with two outlets. */
    fun placeOn(levelId: String, parentId: String, variant: com.simpleelektrocad.core.model.Variant, x: Double, y: Double, free: Boolean = false): String? {
        val (n0, item, circuit) = Plans.placeOn(_project.value, levelId, parentId, variant.type, x, y, free)
        if (item == null) return null
        val n = n0.mapRoots { r -> if (r.find(item.blockId) != null) r.update(item.blockId) { variant.apply(it) } else r }
        commit(n)
        return circuit
    }

    /** Moves one point to another circuit. */
    fun moveToCircuit(levelId: String, itemId: String, circuitId: String) = commit(Plans.moveToCircuit(_project.value, levelId, itemId, circuitId))

    /** Places one more point of a device that is in the schema but not (fully) on the plan. */
    fun placeExisting(levelId: String, blockId: String, x: Double, y: Double, free: Boolean = false): Boolean {
        val (n, item) = Plans.placeExisting(_project.value, levelId, blockId, x, y, free)
        if (item == null) return false
        commit(n)
        return true
    }

    fun setOutlets(levelId: String, itemId: String, outlets: Int) = commit(Plans.setOutlets(_project.value, levelId, itemId, outlets))

    fun setFree(levelId: String, itemId: String, free: Boolean) = commit(Plans.setFree(_project.value, levelId, itemId, free), record = false)

    /** Adds a free object (furniture) and returns its id. */
    fun addObject(levelId: String, preset: ObjectPreset, x: Double, y: Double, name: String): String? {
        val (n, o) = Plans.addObject(_project.value, levelId, preset, x, y, name)
        if (o != null) commit(n, record = false)
        return o?.id
    }

    fun updateObject(levelId: String, o: PlanObject) = commit(Plans.updateObject(_project.value, levelId, o), record = false)

    fun rotateObject(levelId: String, id: String) = commit(Plans.rotateObject(_project.value, levelId, id), record = false)

    fun removeObject(levelId: String, id: String) = commit(Plans.removeObject(_project.value, levelId, id), record = false)

    /** Fixes or frees a room ([roomId]) or, with null, every room and object of the level: locked ones do not move under the finger. */
    fun setLocked(levelId: String, roomId: String?, locked: Boolean) = commit(Plans.setLocked(_project.value, levelId, roomId, locked), record = false)

    fun setObjectLocked(levelId: String, id: String, locked: Boolean) = commit(Plans.setObjectLocked(_project.value, levelId, id, locked), record = false)

    // ------------------------------------------------------------------ cables on the plan

    /**
     * Lays cable of [circuitId] to a point or to device [itemId], going on from run [runId] (null: a new run or branch).
     * Returns the run, null when the device is on another circuit.
     */
    fun layCable(levelId: String, circuitId: String, runId: String?, x: Double, y: Double, itemId: String?): String? {
        val (n, run) = CableRoutes.extend(_project.value, levelId, circuitId, runId, x, y, itemId) ?: return null
        if (n != _project.value) commit(n, record = false)
        return run
    }

    fun autoCable(levelId: String, circuitId: String, layer: PlanLayer = PlanLayer.ALL) = commit(CableRoutes.auto(_project.value, levelId, circuitId, layer), record = false)

    /** Lays the circuits that have no cable on this level yet; returns how many. */
    fun autoCables(levelId: String, layer: PlanLayer = PlanLayer.ALL): Int {
        val (n, laid) = CableRoutes.autoAll(_project.value, levelId, layer)
        if (laid > 0) commit(n, record = false)
        return laid
    }

    fun shortenCable(levelId: String, runId: String) = commit(CableRoutes.removeLast(_project.value, levelId, runId), record = false)

    fun removeCables(levelId: String, circuitId: String, layer: PlanLayer = PlanLayer.ALL) =
        commit(CableRoutes.removeAll(_project.value, levelId, circuitId, layer), record = false)

    // ------------------------------------------------------------------ the architect's plan under a level

    private val _loadingUnderlay = MutableStateFlow(false)
    val loadingUnderlay: StateFlow<Boolean> = _loadingUnderlay.asStateFlow()

    /**
     * Puts the picture or DXF file [name] under a level. Reading a large drawing takes a while, so it runs beside the
     * screen; [onMessage] gets what went wrong or what the user should check, [onDone] is called when the plan is there.
     */
    fun loadUnderlay(levelId: String, name: String, read: () -> ByteArray, jpeg: (ByteArray) -> String, onMessage: (String) -> Unit, onDone: () -> Unit = {}) {
        if (_loadingUnderlay.value) return
        _loadingUnderlay.value = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = read()
                    val kind = Underlays.kindOf(bytes)
                    Underlays.refusal(kind)?.let { error(it) }
                    val level = Plans.level(_project.value, levelId) ?: error(tr("Не удалось прочитать файл"))
                    if (kind == Underlays.Kind.DXF) DxfReader.read(name, bytes.inputStream()).let { d ->
                        Underlays.placed(d.underlay, level) to when {
                            d.skipped > 0 -> tr("Чертёж очень большой: мелкие детали не показаны.")
                            d.guessed -> tr("В файле нет верных единиц. Проверьте масштаб по двум точкам.")
                            else -> null
                        }
                    } else Underlays.fromJpeg(name, jpeg(bytes), level) to tr("Теперь задайте масштаб: отметьте две точки с известным расстоянием.")
                }
            }
            _loadingUnderlay.value = false
            r.onSuccess { (u, note) ->
                commit(Underlays.set(_project.value, levelId, u), record = false)
                note?.let(onMessage); onDone()
            }.onFailure { onMessage(if (it is OutOfMemoryError) tr("Файл слишком большой для этого устройства.") else tr("Ошибка: {0}", it.message ?: it.javaClass.simpleName)) }
        }
    }

    fun setUnderlay(levelId: String, f: (PlanUnderlay) -> PlanUnderlay) {
        val u = Plans.level(_project.value, levelId)?.underlay ?: return
        val n = f(u)
        if (n != u) commit(Underlays.set(_project.value, levelId, n), record = false)
    }

    /** Like [setUnderlay] while a slider moves: one undo step at [endDrag]. */
    fun previewUnderlay(levelId: String, f: (PlanUnderlay) -> PlanUnderlay) {
        val base = dragBase ?: _project.value.also { dragBase = it }
        val u = Plans.level(base, levelId)?.underlay ?: return
        _project.value = Underlays.set(base, levelId, f(u))
    }

    fun removeUnderlay(levelId: String) = commit(Underlays.set(_project.value, levelId, null), record = false)

    /** A room between two corners tapped on the plan; null when they are too close together. */
    fun addRoomAt(levelId: String, name: String, ax: Double, ay: Double, bx: Double, by: Double): String? {
        val (n, room) = Plans.addRoomAt(_project.value, levelId, name, ax, ay, bx, by)
        if (room != null) commit(n)
        return room?.id
    }

    fun setCircuitLines(l: CircuitLines) = commit(_project.value.let { it.copy(plan = it.plan.copy(circuitLines = l)) }, record = false)

    fun setCabling(c: CableSettings) = commit(_project.value.let { it.copy(plan = it.plan.copy(cabling = c.sanitized())) }, record = false)

    /** Project when the current drag began: every step is applied to it, the whole drag is one undo step. */
    private var dragBase: Project? = null

    /** Drags [target] by (dx, dy) metres from where the drag began; [endDrag] finishes it. */
    fun drag(levelId: String, target: PlanTarget, dx: Double, dy: Double) {
        val base = dragBase ?: _project.value.also { dragBase = it }
        _project.value = when (target) {
            is PlanTarget.Item -> {
                val i = Plans.level(base, levelId)?.items?.firstOrNull { it.id == target.itemId } ?: return
                Plans.moveItem(base, levelId, i.id, i.x + dx, i.y + dy)
            }
            is PlanTarget.Room -> Plans.dragRoom(base, levelId, target.roomId, target.edges, dx, dy)
            is PlanTarget.Underlay -> Underlays.set(base, levelId, Plans.level(base, levelId)?.underlay?.let { it.copy(x = it.x + dx, y = it.y + dy) })
            is PlanTarget.Cable -> CableRoutes.drag(base, levelId, target, dx, dy)
            is PlanTarget.Obj -> Plans.dragObject(base, levelId, target.objectId, target.edges, dx, dy)
            is PlanTarget.Opening -> {
                val r = Plans.level(base, levelId)?.rooms?.firstOrNull { it.id == target.roomId } ?: return
                val o = r.openings.firstOrNull { it.id == target.openingId }?.fitted(r) ?: return
                val along = if (o.side == com.simpleelektrocad.core.model.WallSide.N || o.side == com.simpleelektrocad.core.model.WallSide.S) dx else dy
                Plans.dragOpening(base, levelId, target.roomId, target.openingId, target.part, along)
            }
        }
    }

    fun endDrag() {
        val base = dragBase ?: return
        dragBase = null
        val p = _project.value
        if (p == base) return
        _project.value = base
        commit(p, record = false)
    }

    // ------------------------------------------------------------------ AI: generation

    /**
     * Applies a description to the current schema: counts set the number per room, "+"/"-" add or remove,
     * rooms not mentioned stay as they are; an empty schema is generated. The text is kept in the description log
     * with every fragment marked as recognised or not.
     */
    fun generateOffline(text: String) {
        val r = TextParser.parse(text)
        if (r.parts.none { it.recognized }) {
            _ai.value = AiState(message = tr("Не удалось распознать ни одного элемента. Пример: «Кухня: 6 розеток, плита; Ванная: 2 светильника»."), isError = true)
            return
        }
        val cur = _project.value
        val a = Description.apply(cur, r.parts, if (r.mainAmpereGiven) r.spec.mainAmpere else null, r.spec.threePhase)
        logDescription(cur, a, DescriptionEntry(DescSource.TEXT, text.trim(), a.lines, System.currentTimeMillis()))
    }

    private fun logDescription(cur: Project, a: Description.Applied, entry: DescriptionEntry) {
        commit(cur.copy(root = a.root, descriptionLog = (cur.descriptionLog + entry).takeLast(100)), record = false)
        changeBase = null
        val ok = entry.lines.count { it.status == LineStatus.OK }
        val bad = entry.lines.count { it.status == LineStatus.UNKNOWN || it.status == LineStatus.NOT_FOUND }
        val what = if (a.changed) tr("Схема обновлена") else tr("Схема не изменилась")
        _ai.value = AiState(message = tr("{0}. Распознано: {1}", what, ok) + if (bad > 0) tr(", не распознано: {0} (отмечено в истории).", bad) else ".")
    }

    // ------------------------------------------------------------------ PRO: subscription and sign-in

    data class ProUi(
        /** false: this build has no PRO server; AI cannot be used. */
        val configured: Boolean,
        val status: ProStatus = ProStatus(),
        /** e-mail a sign-in code was sent to; empty when no code is pending */
        val codeSentTo: String = "",
        val busy: Boolean = false,
        val message: String = "",
        val isError: Boolean = false,
    )

    private val proClient = ProClient(proConfig)
    private var session: ProSession? = loadSession()
    private val _pro = MutableStateFlow(ProUi(proConfig.configured, ProStatus(signedIn = session != null, email = session?.email ?: "")))
    val pro: StateFlow<ProUi> = _pro.asStateFlow()

    private fun loadSession(): ProSession? {
        val access = prefs.getString("pro_access"); val refresh = prefs.getString("pro_refresh")
        if (access.isBlank() || refresh.isBlank()) return null
        return ProSession(access, refresh, prefs.getString("pro_expires").toLongOrNull() ?: 0L, prefs.getString("pro_email"))
    }

    private fun storeSession(s: ProSession?) {
        session = s
        prefs.putString("pro_access", s?.accessToken ?: ""); prefs.putString("pro_refresh", s?.refreshToken ?: "")
        prefs.putString("pro_expires", s?.expiresAt?.toString() ?: ""); prefs.putString("pro_email", s?.email ?: "")
    }

    /** A valid access token, refreshed when it is about to expire; null when signed out. */
    private suspend fun freshSession(): ProSession? {
        val s = session ?: return null
        if (!s.needsRefresh()) return s
        return try {
            withContext(Dispatchers.IO) { proClient.refresh(s) }.also { storeSession(it) }
        } catch (e: ProException) {
            if (e.code in 400..499) { storeSession(null); null } else throw e
        }
    }

    private fun proTask(busy: Boolean = true, block: suspend () -> Unit) {
        if (!_pro.value.configured) return
        _pro.value = _pro.value.copy(busy = busy, message = "", isError = false)
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                _pro.value = _pro.value.copy(message = e.message ?: e.javaClass.simpleName, isError = true)
            } finally {
                _pro.value = _pro.value.copy(busy = false)
            }
        }
    }

    /** Asks the server whether PRO is active (on start, after payment, when the AI tab opens). */
    fun refreshPro(quiet: Boolean = true) = proTask(busy = !quiet) {
        val st = withContext(Dispatchers.IO) { proClient.status(freshSession()) }
        if (!st.signedIn && session != null) storeSession(null)
        _pro.value = _pro.value.copy(status = st)
    }

    fun proSendCode(email: String) = proTask {
        withContext(Dispatchers.IO) { proClient.sendCode(email) }
        _pro.value = _pro.value.copy(codeSentTo = email.trim(), message = tr("Код отправлен на {0}.", email.trim()))
    }

    fun proVerify(code: String) = proTask {
        val email = _pro.value.codeSentTo
        val s = withContext(Dispatchers.IO) { proClient.verify(email, code) }
        storeSession(s)
        val st = withContext(Dispatchers.IO) { proClient.status(s) }
        _pro.value = _pro.value.copy(status = st, codeSentTo = "", message = "")
    }

    fun proCancelCode() { _pro.value = _pro.value.copy(codeSentTo = "", message = "", isError = false) }

    /** Opens the Mollie payment page; the app checks the status again when it comes back. */
    fun proCheckout(open: (String) -> Unit) = proTask {
        val s = freshSession() ?: throw ProException(401, tr("Войдите снова."))
        val url = withContext(Dispatchers.IO) { proClient.checkout(s) }
        open(url)
        _pro.value = _pro.value.copy(message = tr("После оплаты вернитесь в приложение и нажмите «Обновить статус»."))
    }

    fun proCancel() = proTask {
        val s = freshSession() ?: return@proTask
        withContext(Dispatchers.IO) { proClient.cancel(s) }
        _pro.value = _pro.value.copy(status = withContext(Dispatchers.IO) { proClient.status(s) }, message = tr("Подписка отменена; PRO работает до конца оплаченного периода."))
    }

    fun proSignOut() = proTask {
        session?.let { s -> withContext(Dispatchers.IO) { proClient.signOut(s) } }
        storeSession(null)
        _pro.value = ProUi(_pro.value.configured, withContext(Dispatchers.IO) { runCatching { proClient.status(null) }.getOrDefault(ProStatus()) })
    }

    init { if (proConfig.configured) refreshPro() }

    /** Claude through the PRO server (main app, desktop) or Gemini Nano (Nano app); chosen by the build flavor. */
    val engine: AiEngine = newEngine { session?.accessToken ?: "" }

    init { engine.refresh(viewModelScope) }

    fun refreshEngine() = engine.refresh(viewModelScope)
    fun downloadModel() = engine.download(viewModelScope)

    private fun withEngine(busyText: String, block: suspend (AiEngine) -> Unit) {
        if (!_pro.value.status.active) {
            _ai.value = AiState(message = tr("ИИ доступен в версии PRO."), isError = true); return
        }
        _ai.value = AiState(busy = true, message = busyText)
        viewModelScope.launch {
            try {
                if (engine.needsKey && freshSession() == null) throw ProException(401, tr("Войдите в PRO снова."))
                block(engine)
            } catch (e: Exception) {
                _ai.value = AiState(message = tr("Ошибка {0}: {1}", engine.name, e.message ?: e.javaClass.simpleName), isError = true)
            }
        }
    }

    fun generateWithAi(text: String) = withEngine(tr("{0} думает…", engine.name)) { a ->
        val d = a.design(text)
        // what the model understood, as description fragments; removals are read by the offline parser
        val parts = d.spec.rooms.flatMap { room ->
            room.items.map { TextParser.Part("${Description.roomName(Description.canon(room.name))}: ${Description.quantity(it.type, it.count)}", room.name, it.type, it.count) }
        } + TextParser.parse(text).parts.filter { it.mode == TextParser.Mode.REMOVE }
        val cur = _project.value
        val ap = Description.apply(cur, parts, d.spec.mainAmpere.takeIf { Regex("\\d{2,3}\\s*[aA]").containsMatchIn(text) }, d.spec.threePhase)
        val notes = d.notes.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { DescLine(it, LineStatus.NOTE) }
        logDescription(cur, ap, DescriptionEntry(DescSource.AI, text.trim(), ap.lines + notes, System.currentTimeMillis()))
    }

    /** Photo of a distribution board or of a paper schema -> block tree, then error evaluation. */
    /** @param asNewBoard add the recognised board to the project instead of replacing the main board */
    fun readPhoto(photo: Photo, hint: String, asNewBoard: Boolean = false) =
        withEngine(tr("{0} читает фото… (это может занять до минуты)", engine.name)) { a ->
            val r = a.readPhoto(photo, hint)
            val cur = _project.value
            val p = if (asNewBoard) cur.copy(extraBoards = cur.extraBoards + NamedBoard(r.boardName.ifBlank { "BORD ${cur.extraBoards.size + 2}" }, r.root))
            else cur.copy(name = r.boardName.ifBlank { cur.name }, root = r.root)
            commit(p)
            _selected.value = null
            val f = RuleEngine.check(p).filter { it.rootId == r.root.id }
            val s = RuleEngine.summary(f)
            _ai.value = AiState(
                message = tr("Распознано устройств: {0}. Проверка: ошибок {1}, предупреждений {2}.", r.deviceCount, s.errors, s.warnings) +
                    (if (r.notes.isNotBlank()) tr("\n\nЗаметки распознавания: {0}", r.notes) else "") +
                    tr("\n\nПроверьте значения на схеме — их можно поправить касанием."),
            )
        }

    /** Breaking capacity of a breaker: steps through "not given" and the standard values. */
    fun cycleBreakingCapacity(id: String) = edit(id) { b ->
        val list = listOf<Double?>(null) + Standards.standardBreakingCapacities
        b.copy(breakingCapacityKa = list[(list.indexOf(b.breakingCapacityKa) + 1) % list.size])
    }

    fun reviewWithAi(question: String) = withEngine(tr("{0} думает…", engine.name)) { a ->
        _ai.value = AiState(message = a.review(_project.value, findings.value, question))
    }
}
