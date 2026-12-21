package com.simpleelektrocad.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.simpleelektrocad.core.ai.ClaudeAssistant
import com.simpleelektrocad.core.ai.SchemaGenerator
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.NamedBoard
import com.simpleelektrocad.core.model.BlockType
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
import com.simpleelektrocad.core.rules.Finding
import com.simpleelektrocad.core.rules.RuleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val file = File(app.filesDir, "project.json")
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _project = MutableStateFlow(load())
    val project: StateFlow<Project> = _project.asStateFlow()

    val findings: StateFlow<List<Finding>> = _project
        .map { RuleEngine.check(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RuleEngine.check(_project.value))

    val calcs: StateFlow<List<Calculations.CircuitCalc>> = _project
        .map { Calculations.analyze(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Calculations.analyze(_project.value))

    /** true = EPLAN sheets, false = compact overview. */
    private val _eplan = MutableStateFlow(prefs.getBoolean("eplan", true))
    val eplan: StateFlow<Boolean> = _eplan.asStateFlow()
    fun setEplan(v: Boolean) { _eplan.value = v; prefs.edit().putBoolean("eplan", v).apply() }

    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected.asStateFlow()

    private val undoStack = ArrayDeque<Project>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    /** PRO with extended AI: the AI service is configured at build time, nothing to enter in the app. */
    val proAvailable: Boolean = BuildConfig.PRO_AI_KEY.isNotBlank() || BuildConfig.PRO_AI_URL.isNotBlank()

    init { prefs.edit().remove("anthropic_api_key").apply() } // key entered in older versions

    data class AiState(val busy: Boolean = false, val message: String = "", val isError: Boolean = false)
    private val _ai = MutableStateFlow(AiState())
    val ai: StateFlow<AiState> = _ai.asStateFlow()

    // ------------------------------------------------------------------ persistence

    private fun load(): Project = runCatching { ProjectJson.decode(file.readText()) }.getOrElse { Project() }

    private fun save(p: Project) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { file.writeText(ProjectJson.encode(p)) } }
    }

    private fun commit(p: Project) {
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

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        _canUndo.value = undoStack.isNotEmpty()
        _project.value = prev
        save(prev)
    }

    // ------------------------------------------------------------------ editing

    fun select(id: String?) { _selected.value = id }

    fun selectedBlock(): Block? = _selected.value?.let { _project.value.findBlock(it) }

    fun addChild(parentId: String, type: BlockType) {
        val b = Block.create(type)
        editRoot { it.insert(parentId, b) }
        _selected.value = b.id
    }

    fun updateBlock(b: Block) = editRoot { root -> root.update(b.id) { old -> b.copy(children = old.children) } }

    fun delete(id: String) {
        val p = _project.value
        if (id == p.root.id) return
        if (p.extraBoards.any { it.root.id == id }) commit(p.copy(extraBoards = p.extraBoards.filter { it.root.id != id }))
        else editRoot { it.remove(id) }
        if (_selected.value == id) _selected.value = null
    }

    fun shift(id: String, delta: Int) = editRoot { it.shift(id, delta) }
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
        commit(ex.build()); _selected.value = null
        _ai.value = AiState(message = "Загружен пример: ${ex.title}")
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

    fun cyclePoles(id: String) = edit(id) { b -> b.copy(poles = when (b.poles) { 2 -> 3; 3 -> 4; else -> 2 }, cableCores = null) }

    fun cycleCurve(id: String) = edit(id) { b -> b.copy(curve = when (b.effectiveCurve) { "B" -> "C"; "C" -> "D"; else -> "B" }) }

    fun cycleSensitivity(id: String) = edit(id) { b -> b.copy(sensitivityMa = when (b.sensitivityMa) { 30 -> 100; 100 -> 300; else -> 30 }) }

    fun setLength(id: String, m: Double?) = edit(id) { b -> b.copy(cableLengthM = m?.takeIf { it > 0 }) }

    fun newProject() {
        commit(Project())
        _selected.value = null
    }

    fun importJson(text: String): Boolean = runCatching {
        commit(ProjectJson.decode(text)); _selected.value = null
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

    fun autoFixAll() = editRoot { RuleEngine.autoFix(it, networkImpedanceOhm = _project.value.networkImpedanceOhm) }

    // ------------------------------------------------------------------ AI: generation

    fun generateOffline(text: String) {
        val r = TextParser.parse(text)
        if (r.spec.rooms.isEmpty()) {
            _ai.value = AiState(message = "Не удалось распознать ни одного элемента. Пример: «Кухня: 6 розеток, плита; Ванная: 2 светильника».", isError = true)
            return
        }
        val root = SchemaGenerator.generate(r.spec)
        commit(_project.value.copy(root = root))
        val rooms = r.spec.rooms.joinToString { "${it.name} (${it.items.sumOf { i -> i.count }})" }
        val skipped = if (r.unrecognized.isNotEmpty()) "\nНе распознано: ${r.unrecognized.joinToString("; ")}" else ""
        _ai.value = AiState(message = "Схема собрана офлайн. Помещения: $rooms.$skipped")
    }

    private fun withAssistant(block: (ClaudeAssistant) -> Unit) {
        if (!proAvailable) {
            _ai.value = AiState(message = "Функция доступна в версии ПРО с расширенным ИИ.", isError = true); return
        }
        _ai.value = AiState(busy = true, message = "ИИ думает…")
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ClaudeAssistant(
                        apiKey = BuildConfig.PRO_AI_KEY.ifBlank { "pro" },
                        baseUrl = BuildConfig.PRO_AI_URL.ifBlank { null },
                    ).use(block) }
            } catch (e: Exception) {
                _ai.value = AiState(message = "Ошибка ИИ: ${e.message ?: e.javaClass.simpleName}", isError = true)
            }
        }
    }

    fun generateWithClaude(text: String) = withAssistant { a ->
        val d = a.designFromDescription(text)
        val root = SchemaGenerator.generate(d.spec)
        viewModelScope.launch {
            commit(_project.value.copy(root = root))
            _ai.value = AiState(message = "Схема собрана с помощью Claude.\n${d.notes}".trim())
        }
    }

    /** Photo of a distribution board or of a paper schema -> block tree, then error evaluation. */
    /** @param asNewBoard add the recognised board to the project instead of replacing the main board */
    fun readPhoto(uri: Uri, hint: String, asNewBoard: Boolean = false) = withAssistant { a ->
        _ai.value = AiState(busy = true, message = "Claude читает фото… (это может занять до минуты)")
        val jpeg = Photos.toBase64Jpeg(getApplication(), uri)
        val r = a.readBoardPhoto(jpeg, "image/jpeg", hint)
        viewModelScope.launch {
            val cur = _project.value
            val p = if (asNewBoard) cur.copy(extraBoards = cur.extraBoards + NamedBoard(r.boardName.ifBlank { "BORD ${cur.extraBoards.size + 2}" }, r.root))
            else cur.copy(name = r.boardName.ifBlank { cur.name }, root = r.root)
            commit(p)
            _selected.value = null
            val f = RuleEngine.check(p).filter { it.rootId == r.root.id }
            val s = RuleEngine.summary(f)
            _ai.value = AiState(
                message = "Распознано устройств: ${r.deviceCount}. Проверка: ошибок ${s.errors}, предупреждений ${s.warnings}." +
                    (if (r.notes.isNotBlank()) "\n\nЗаметки распознавания: ${r.notes}" else "") +
                    "\n\nПроверьте значения на схеме — их можно поправить касанием.",
            )
        }
    }

    fun reviewWithClaude(question: String) = withAssistant { a ->
        val text = a.review(_project.value, findings.value, question)
        _ai.value = AiState(message = text)
    }
}
