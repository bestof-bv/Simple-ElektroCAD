package com.simpleelektrocad.core.rules

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.consumers
import com.simpleelektrocad.core.model.allConsumers
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.descendants
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.insertAfter
import com.simpleelektrocad.core.model.move
import com.simpleelektrocad.core.model.newId
import com.simpleelektrocad.core.model.parentOf
import com.simpleelektrocad.core.model.remove
import com.simpleelektrocad.core.model.rooms
import com.simpleelektrocad.core.model.socketCount
import com.simpleelektrocad.core.model.update
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.model.localDescendants
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.WetZones
import com.simpleelektrocad.core.model.Plans

enum class Severity { ERROR, WARNING, INFO }

/** An automatic correction. [apply] receives the current root and returns the corrected root. */
class Fix(val title: String, val apply: (Block) -> Block)

data class Finding(
    val ruleId: String,
    val severity: Severity,
    val message: String,
    val blockId: String? = null,
    val fix: Fix? = null,
    /** Supply tree the finding belongs to (set by check(project)). */
    val rootId: String? = null,
)

/**
 * Expert-system style checker for an eendraadschema, based on (simplified) AREI rules.
 * Every rule explains itself and, when possible, offers an automatic fix.
 */
object RuleEngine {

    /** Checks every supply tree; with several supplies each message is prefixed with its board name. */
    fun check(project: Project): List<Finding> = project.roots.flatMap { r ->
        check(project, r).map { f ->
            f.copy(rootId = r.id, message = if (project.hasSeveralSupplies) "[${project.titleOf(r)}] ${f.message}" else f.message)
        }
    }

    /** Checks one tree with the settings of [project] (profile, earthing, Ik max, grid impedance). */
    fun check(root: Block, networkImpedanceOhm: Double = 0.3): List<Finding> =
        check(Project(root = root, networkImpedanceOhm = networkImpedanceOhm), root)

    /** Checks supply tree [root] with the settings of [project]. */
    fun check(project: Project, root: Block): List<Finding> {
        val ctx = Ctx(root, project.copy(root = root, extraBoards = emptyList()))
        val out = mutableListOf<Finding>()
        out += structure(ctx)
        out += mainRcd(ctx)
        out += unprotected(ctx)
        out += wet30mA(ctx)
        out += wetZones(ctx)
        out += evCharger(ctx)
        out += cableVsBreaker(ctx)
        out += socketCircuits(ctx)
        out += dedicated(ctx)
        out += applianceRating(ctx)
        out += selectivity(ctx)
        out += empty(ctx)
        out += load(ctx)
        out += calculations(ctx)
        out += earthing(ctx)
        out += breakingCapacity(ctx)
        out += derated(ctx)
        out += twoWay(ctx)
        return out.sortedBy { it.severity.ordinal }
    }

    /**
     * Applies fixes one at a time (re-checking after each) until no fixable ERROR/WARNING remains.
     * Each (rule, block) pair is tried a bounded number of times, so the loop always terminates.
     */
    fun autoFix(root: Block, includeWarnings: Boolean = true, maxSteps: Int = 200, networkImpedanceOhm: Double = 0.3): Block =
        autoFix(Project(root = root, networkImpedanceOhm = networkImpedanceOhm), root, includeWarnings, maxSteps)

    /** Fixes supply tree [root] using the settings of [project]. */
    fun autoFix(project: Project, root: Block, includeWarnings: Boolean = true, maxSteps: Int = 200): Block {
        var current = root
        val attempts = HashMap<String, Int>()
        repeat(maxSteps) {
            val next = check(project, current).firstOrNull { f ->
                f.fix != null &&
                    (f.severity == Severity.ERROR || (includeWarnings && f.severity == Severity.WARNING)) &&
                    (attempts["${f.ruleId}/${f.blockId}"] ?: 0) < 3
            } ?: return current
            attempts.merge("${next.ruleId}/${next.blockId}", 1, Int::plus)
            current = next.fix!!.apply(current)
        }
        return current
    }

    data class Summary(val errors: Int, val warnings: Int, val infos: Int) {
        val ok: Boolean get() = errors == 0
    }

    fun summary(findings: List<Finding>) = Summary(
        findings.count { it.severity == Severity.ERROR },
        findings.count { it.severity == Severity.WARNING },
        findings.count { it.severity == Severity.INFO },
    )

    // ------------------------------------------------------------------ context

    private class Ctx(val root: Block, val settings: Project) {
        val zNet: Double get() = settings.networkImpedanceOhm
        val profile = settings.checks
        val names = Numbering.compute(root)
        fun name(b: Block): String {
            val n = names[b.id]
            return if (b.type == BlockType.AUTOMAAT) "линия ${n ?: "?"} (kring)" else "${b.type.ru}${n?.let { " $it" } ?: ""}"
        }
        fun ancestors(b: Block) = root.ancestorsOf(b.id)
        fun rcdAncestors(b: Block) = ancestors(b).filter { it.type == BlockType.DIFFERENTIEEL }
        fun has30(b: Block) = rcdAncestors(b).any { (it.sensitivityMa ?: 1000) <= Standards.WET_RCD_MA }
    }

    /** The node where the main RCD hangs: the root, or the main switch directly below it. */
    private fun topOf(root: Block): Block {
        var t = root
        while (t.children.size == 1 && t.children[0].type == BlockType.HOOFDSCHAKELAAR) t = t.children[0]
        return t
    }

    private fun mainRcdOf(root: Block): Block? {
        val top = topOf(root)
        return top.children.firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 }
            ?: root.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 }
    }

    /** Ensures a main RCD exists; returns (root, mainRcdId). */
    private fun ensureMainRcd(root: Block): Pair<Block, String> {
        mainRcdOf(root)?.let { return root to it.id }
        val d = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Hoofddifferentieel", ampere = root.ampere ?: 40, sensitivityMa = 300,
        )
        return root.insert(topOf(root).id, d) to d.id
    }

    /** Finds or creates a 30 mA RCD; returns (root, rcdId). */
    private fun ensure30mA(root: Block, preferTypeA: Boolean = true): Pair<Block, String> {
        val existing = root.walk().filter { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 1000) <= 30 }.toList()
        val pick = if (preferTypeA) existing.firstOrNull { it.rcdType == "A" || it.rcdType == "B" } else existing.firstOrNull()
        pick?.let { return root to it.id }
        val (r1, mainId) = ensureMainRcd(root)
        val d = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Differentieel 30mA (natte ruimtes)", ampere = 40, sensitivityMa = 30, rcdType = "A",
        )
        return r1.insert(mainId, d) to d.id
    }

    private fun moveIntoNew30(kringId: String) = Fix("Перенести линию под УЗО 30 mA") { root ->
        val (r, rcd) = ensure30mA(root)
        r.move(kringId, rcd)
    }

    // ------------------------------------------------------------------ rules

    private fun structure(c: Ctx): List<Finding> {
        val out = mutableListOf<Finding>()
        if (c.root.type != BlockType.AANSLUITING) {
            out += Finding("STRUCT_ROOT", Severity.ERROR, "Схема должна начинаться с ввода (Aansluiting).", c.root.id)
        }
        for (p in c.root.walk()) {
            val allowed = BlockType.allowedChildren(p.type)
            for (ch in p.children) {
                if (ch.type in allowed) continue
                val fix = if (ch.type.isConsumer && p.type.category != com.simpleelektrocad.core.model.Category.CONSUMER) {
                    Fix("Поместить «${ch.type.ru}» в отдельную линию (automaat)") { root ->
                        val node = root.find(ch.id) ?: return@Fix root
                        val k = if (node.type.needsDedicatedCircuit) Block.dedicatedCircuit(node)
                        else {
                            val (a, s) = Standards.recommendedCircuit(node.type)
                            Block.create(BlockType.AUTOMAAT).copy(ampere = a, cableSection = s, children = listOf(node))
                        }
                        val parent = root.parentOf(ch.id) ?: return@Fix root
                        val idx = parent.children.indexOfFirst { it.id == ch.id }
                        root.remove(ch.id).insert(parent.id, k, idx)
                    }
                } else null
                out += Finding(
                    "STRUCT_CHILD", Severity.ERROR,
                    "«${ch.type.ru}» нельзя подключать непосредственно к «${p.type.ru}». Потребители подключаются только через автомат (kring).",
                    ch.id, fix,
                )
            }
        }
        return out
    }

    private fun mainRcd(c: Ctx): List<Finding> {
        val rcds = c.root.walk().filter { it.type == BlockType.DIFFERENTIEEL }.toList()
        if (rcds.isEmpty()) return emptyList() // reported by unprotected()
        val main = mainRcdOf(c.root) ?: return emptyList()
        val s = main.sensitivityMa ?: 0
        return if (s > Standards.MAIN_RCD_MAX_MA) listOf(
            Finding(
                "MAIN_RCD_300", Severity.ERROR,
                "Главное УЗО (hoofddifferentieel) должно быть не более 300 mA (сейчас $s mA).", main.id,
                Fix("Установить 300 mA") { r -> r.update(main.id) { it.copy(sensitivityMa = 300) } },
            )
        ) else emptyList()
    }

    private fun unprotected(c: Ctx): List<Finding> {
        val bad = c.root.circuits().filter { c.rcdAncestors(it).isEmpty() }
        if (bad.isEmpty()) return emptyList()
        val ids = bad.map { it.id }
        return listOf(
            Finding(
                "NO_RCD", Severity.ERROR,
                "Линии без УЗО: ${bad.joinToString { c.names[it.id] ?: "?" }}. AREI требует главное УЗО ≤300 mA на вводе.",
                bad.first().id,
                Fix("Добавить главное УЗО 300 mA и перенести линии под него") { root ->
                    var (r, main) = ensureMainRcd(root)
                    for (id in ids) r = r.move(id, main)
                    r
                },
            )
        )
    }

    private fun wet30mA(c: Ctx): List<Finding> = c.root.circuits().mapNotNull { k ->
        // a room with a bath or shower on the plan is a wet room whatever it is called
        val inPlanWetRoom = c.settings.plan.levels.any { l ->
            val wet = WetZones.wetRooms(l)
            wet.isNotEmpty() && l.items.any { i -> k.find(i.blockId) != null && wet.any { it.contains(i.x, i.y) } }
        }
        val wetRoom = inPlanWetRoom || k.rooms().any { Standards.isWetRoom(it) }
        // outdoors: a device outside the building on the plan, or a room called garden, terrace, …
        val outdoor = k.rooms().any { Standards.isOutdoor(it) } || c.settings.plan.levels.any { l ->
            l.items.any { i -> k.find(i.blockId) != null && !Plans.isBoard(k.find(i.blockId)!!) && Plans.isOutdoor(l, i.x, i.y) }
        }
        val wetAppliance = k.consumers().firstOrNull { it.type.needs30mA && it.type != BlockType.LAADPAAL }
        if ((!wetRoom && !outdoor && wetAppliance == null) || c.has30(k)) return@mapNotNull null
        val why = if (outdoor) "наружная установка (улица, сад, терраса)" else if (wetRoom) "ванная комната / влажное помещение" else wetAppliance!!.type.ru
        Finding(
            "WET_30MA", Severity.ERROR,
            "${c.name(k).replaceFirstChar { it.uppercase() }}: $why — требуется УЗО 30 mA (AREI, natte ruimtes / buiten / wasmachine, droogkast, vaatwasser).",
            k.id, moveIntoNew30(k.id),
        )
    }

    /**
     * Devices in the bathroom volumes of the plan (AREI 7.01, in plan): no sockets or switches in volumes 1 and 2,
     * lights there only SELV / class II with IPX4, fixed appliances IPX4; a socket in volume 3 or near a
     * washbasin needs 30 mA.
     */
    private fun wetZones(c: Ctx): List<Finding> {
        val out = mutableListOf<Finding>()
        for (l in c.settings.plan.levels) for (i in l.items) {
            val b = c.root.find(i.blockId) ?: continue
            val what = "${c.name(b).replaceFirstChar { it.uppercase() }} (${l.name})"
            val sink = WetZones.splashAt(l, i.x, i.y)
            if (sink != null && b.type == BlockType.STOPCONTACT) out += Finding("WET_SPLASH", Severity.WARNING,
                "$what: ближе 0,60 м от раковины «${sink.name}» — зона брызг: розетка с защитной крышкой (IP44), УЗО 30 mA; лучше отодвинуть.", b.id)
            val (v, o) = WetZones.volumeAt(l, i.x, i.y) ?: continue
            val near = "${o.wet.ru} «${o.name}»"
            val switch = b.type == BlockType.SCHAKELAAR || b.type == BlockType.WISSELSCHAKELAAR || b.type == BlockType.KRUISSCHAKELAAR
            val board = b.type == BlockType.VERDEELBORD || b.type == BlockType.AANSLUITING
            when {
                v == 0 -> {}
                (v == 1 || v == 2) && (b.type == BlockType.STOPCONTACT || switch || board) -> out += Finding("WET_VOLUME", Severity.ERROR,
                    "$what: в объёме $v ($near) розетки, выключатели и щиты запрещены (AREI 7.01) — перенесите дальше ${fmt(WetZones.V2)} м от края.", b.id)
                v == 1 && b.type == BlockType.LICHTPUNT -> out += Finding("WET_VOLUME", Severity.WARNING,
                    "$what: светильник в объёме 1 ($near) — только SELV ≤ 12 V, IPX4 (AREI 7.01).", b.id)
                v == 2 && b.type == BlockType.LICHTPUNT -> out += Finding("WET_VOLUME", Severity.INFO,
                    "$what: светильник в объёме 2 ($near) — класс II или SELV, не ниже IPX4.", b.id)
                v <= 2 -> out += Finding("WET_VOLUME", Severity.WARNING,
                    "$what: в объёме $v ($near) — только стационарный аппарат, допущенный для этого объёма, IPX4, УЗО 30 mA.", b.id)
                v == 3 && b.type == BlockType.STOPCONTACT && !c.has30(b) -> out += Finding("WET_VOLUME", Severity.ERROR,
                    "$what: розетка в объёме 3 ($near) — нужна защита УЗО 30 mA.", b.id)
            }
        }
        return out
    }

    private fun fmt(v: Double) = String.format(java.util.Locale.ROOT, "%.2f", v).replace('.', ',')

    private fun evCharger(c: Ctx): List<Finding> = c.root.circuits().flatMap { k ->
        if (k.consumers().none { it.type == BlockType.LAADPAAL }) return@flatMap emptyList()
        val rcds = c.rcdAncestors(k).filter { (it.sensitivityMa ?: 1000) <= 30 }
        when {
            rcds.isEmpty() -> listOf(
                Finding(
                    "EV_RCD", Severity.ERROR,
                    "Зарядная станция (laadpaal) в ${c.name(k)} должна быть защищена УЗО 30 mA типа A (с детекцией 6 mA DC) или B.",
                    k.id, moveIntoNew30(k.id),
                )
            )
            rcds.all { it.rcdType == "AC" } -> listOf(
                Finding(
                    "EV_RCD_TYPE", Severity.WARNING,
                    "Для laadpaal УЗО типа AC недостаточно — нужен тип A (или B).", rcds.first().id,
                    Fix("Сменить тип УЗО на A") { r -> r.update(rcds.first().id) { it.copy(rcdType = "A") } },
                )
            )
            else -> emptyList()
        }
    }

    private fun cableVsBreaker(c: Ctx): List<Finding> = c.root.circuits().mapNotNull { k ->
        val a = k.ampere ?: return@mapNotNull Finding(
            "NO_AMPERE", Severity.ERROR, "${c.name(k)}: не указан номинал автомата.", k.id,
            Fix("Установить 16 A") { r -> r.update(k.id) { it.copy(ampere = 16) } },
        )
        val s = k.cableSection ?: return@mapNotNull Finding(
            "NO_SECTION", Severity.ERROR, "${c.name(k)}: не указано сечение кабеля.", k.id,
            Fix("Установить ${Standards.minSectionFor(a)} мм²") { r -> r.update(k.id) { it.copy(cableSection = Standards.minSectionFor(a)) } },
        )
        val max = Standards.maxAmpere(s) ?: return@mapNotNull null
        if (a <= max) return@mapNotNull null
        val need = Standards.minSectionFor(a)
        Finding(
            "CABLE_OVERLOAD", Severity.ERROR,
            "${c.name(k)}: автомат $a A слишком велик для кабеля $s мм² (макс. $max A). Кабель не защищён от перегрузки.",
            k.id,
            Fix("Увеличить сечение до $need мм²") { r -> r.update(k.id) { it.copy(cableSection = need) } },
        )
    }

    private fun socketCircuits(c: Ctx): List<Finding> = c.root.circuits().flatMap { k ->
        val n = k.socketCount()
        if (n == 0) return@flatMap emptyList()
        val out = mutableListOf<Finding>()
        val maxSockets = c.profile.maxSocketsPerCircuit
        if (n > maxSockets) {
            val who = if (maxSockets < Standards.MAX_SOCKETS_PER_CIRCUIT) "профиль «${c.profile.name}» допускает" else "AREI допускает"
            out += Finding(
                "MAX_8_SOCKETS", Severity.ERROR,
                "${c.name(k).replaceFirstChar { it.uppercase() }}: $n розеток — $who максимум $maxSockets на линию.",
                k.id, Fix("Разделить на несколько линий") { r -> splitSockets(r, k.id, maxSockets) },
            )
        }
        val s = k.cableSection
        val minS = c.profile.minSocketSection
        if (s != null && s < minS) {
            out += Finding(
                "SOCKET_SECTION", Severity.ERROR,
                "${c.name(k).replaceFirstChar { it.uppercase() }}: линия с розетками должна иметь сечение не менее $minS мм².",
                k.id, Fix("Установить $minS мм²") { r -> r.update(k.id) { it.copy(cableSection = minS) } },
            )
        }
        val a = k.ampere
        val maxA = c.profile.maxSocketAmpere
        if (a != null && a > maxA && k.consumers().all { it.type == BlockType.STOPCONTACT }) {
            out += Finding(
                "SOCKET_AMPERE", Severity.ERROR,
                "${c.name(k).replaceFirstChar { it.uppercase() }}: розеточная линия — максимум $maxA A (сейчас $a A).",
                k.id, Fix("Установить $maxA A") { r -> r.update(k.id) { it.copy(ampere = maxA) } },
            )
        }
        out
    }

    /** Moves sockets beyond the 8th into a new circuit placed right after the original one. */
    fun splitSockets(root: Block, kringId: String, maxSockets: Int = Standards.MAX_SOCKETS_PER_CIRCUIT): Block {
        val k = root.find(kringId) ?: return root
        var total = 0
        val keep = mutableListOf<Block>()
        val moved = mutableListOf<Block>()
        for (ch in k.children) {
            if (ch.type != BlockType.STOPCONTACT) { keep += ch; continue }
            val free = maxSockets - total
            when {
                ch.count <= free -> { keep += ch; total += ch.count }
                free > 0 -> {
                    keep += ch.copy(count = free)
                    moved += ch.copy(id = newId(), count = ch.count - free)
                    total = maxSockets
                }
                else -> moved += ch
            }
        }
        if (moved.isEmpty()) return root
        val nk = k.copy(id = newId(), label = "", children = moved)
        return root.update(kringId) { it.copy(children = keep) }.insertAfter(kringId, nk)
    }

    private fun dedicated(c: Ctx): List<Finding> = c.root.circuits().flatMap { k ->
        val cons = k.consumers()
        if (cons.size <= 1) return@flatMap emptyList()
        cons.filter { it.type.needsDedicatedCircuit }.map { app ->
            Finding(
                "DEDICATED", Severity.WARNING,
                "«${app.type.ru}» в ${c.name(k)} делит линию с другими потребителями. Для мощных приборов нужна отдельная линия.",
                app.id,
                Fix("Вынести «${app.type.ru}» в отдельную линию") { r ->
                    val node = r.find(app.id) ?: return@Fix r
                    val nk = Block.dedicatedCircuit(node)
                    r.remove(app.id).insertAfter(k.id, nk)
                },
            )
        }
    }

    private fun applianceRating(c: Ctx): List<Finding> = c.root.circuits().mapNotNull { k ->
        val cons = k.consumers()
        val app = cons.singleOrNull()?.takeIf { it.type.needsDedicatedCircuit } ?: return@mapNotNull null
        val (a, s) = Standards.recommendedCircuit(app.type)
        val cur = k.ampere ?: return@mapNotNull null
        if (cur >= a || k.poles >= 3) return@mapNotNull null
        Finding(
            "APPLIANCE_RATING", Severity.WARNING,
            "${c.name(k).replaceFirstChar { it.uppercase() }}: для «${app.type.ru}» обычно нужен автомат $a A и кабель $s мм² (сейчас $cur A).",
            k.id,
            Fix("Установить $a A / $s мм²") { r ->
                r.update(k.id) { it.copy(ampere = a, cableSection = maxOf(s, it.cableSection ?: 0.0)) }
            },
        )
    }

    private fun selectivity(c: Ctx): List<Finding> {
        val out = mutableListOf<Finding>()
        for (b in c.root.walk()) {
            if (b.type != BlockType.AUTOMAAT) continue
            val a = b.ampere ?: continue
            val upstream = c.ancestors(b).lastOrNull { it.ampere != null && it.type != BlockType.DIFFERENTIEEL } ?: continue
            val ua = upstream.ampere!!
            if (a > ua) {
                out += Finding(
                    "SELECTIVITY", Severity.ERROR,
                    "${c.name(b).replaceFirstChar { it.uppercase() }}: $a A больше, чем вышестоящий «${upstream.type.ru}» ($ua A).",
                    b.id,
                )
            }
        }
        // RCD rated current vs. sum of downstream breakers (simple heuristic)
        for (d in c.root.walk().filter { it.type == BlockType.DIFFERENTIEEL }) {
            val ia = d.ampere ?: continue
            val maxBreaker = d.descendants().filter { it.type == BlockType.AUTOMAAT }.maxOfOrNull { it.ampere ?: 0 } ?: 0
            if (maxBreaker > ia) {
                val next = Standards.standardRcdAmpere.firstOrNull { it >= maxBreaker } ?: 100
                out += Finding(
                    "RCD_RATING", Severity.ERROR,
                    "УЗО ${d.sensitivityMa ?: "?"} mA ($ia A) меньше, чем автомат ниже по схеме ($maxBreaker A).",
                    d.id, Fix("Установить УЗО $next A") { r -> r.update(d.id) { it.copy(ampere = next) } },
                )
            }
        }
        return out
    }

    private fun empty(c: Ctx): List<Finding> = c.root.walk().filter {
        (it.type == BlockType.AUTOMAAT || it.type == BlockType.DIFFERENTIEEL) && it.children.isEmpty()
    }.map { b ->
        Finding(
            "EMPTY", Severity.WARNING,
            "${c.name(b).replaceFirstChar { it.uppercase() }} без потребителей.", b.id,
            Fix("Удалить пустой блок") { r -> r.remove(b.id) },
        )
    }.toList()

    private fun load(c: Ctx): List<Finding> {
        val cons = c.root.allConsumers()
        if (cons.isEmpty()) return emptyList()
        val installed = cons.sumOf { it.effectivePowerW }
        // Simultaneity: the largest appliance 100 %, the second 50 %, other big appliances 25 %,
        // lights 70 %, sockets 10 %, small fixed consumers 50 %.
        val big = cons.filter { it.type.needsDedicatedCircuit }.map { it.effectivePowerW.toDouble() }.sortedDescending()
        val bigDemand = big.mapIndexed { i, w -> w * when (i) { 0 -> 1.0; 1 -> 0.5; else -> 0.25 } }.sum()
        val demand = bigDemand + cons.filterNot { it.type.needsDedicatedCircuit }.sumOf {
            it.effectivePowerW * when (it.type) {
                BlockType.STOPCONTACT -> 0.1
                BlockType.LICHTPUNT -> 0.7
                else -> 0.5
            }
        }
        val a = c.root.ampere ?: return emptyList()
        val capacity = when (c.root.poles) { 4 -> a * 400 * 1.732; 3 -> a * 230 * 1.732; else -> a * 230.0 }
        val pct = (demand / capacity * 100).toInt()
        val kw = { w: Double -> String.format(java.util.Locale.ROOT, "%.1f", w / 1000) }
        val reserve = c.profile.loadReservePct
        val usable = capacity * (100 - reserve) / 100.0
        if (reserve > 0 && demand <= capacity && demand > usable) return listOf(
            Finding(
                "LOAD", Severity.WARNING,
                "Расчётная нагрузка ≈ ${kw(demand)} кВт — $pct % от ввода ${kw(capacity)} кВт: профиль «${c.profile.name}» требует запас $reserve %.",
                c.root.id,
            )
        )
        return if (demand > capacity) listOf(
            Finding(
                "LOAD", Severity.WARNING,
                "Расчётная нагрузка ≈ ${kw(demand)} кВт превышает мощность ввода ${kw(capacity)} кВт ($pct %). Рассмотрите больший ввод, трёхфазное подключение или динамическое управление нагрузкой (laadpaal).",
                c.root.id,
            )
        ) else listOf(
            Finding(
                "LOAD", Severity.INFO,
                "Установленная мощность ${kw(installed.toDouble())} кВт, расчётная ≈ ${kw(demand)} кВт — $pct % от ввода (${kw(capacity)} кВт).",
                c.root.id,
            )
        )
    }

    private fun calculations(c: Ctx): List<Finding> {
        val project = c.settings
        val calcs = Calculations.analyze(project)
        val out = mutableListOf<Finding>()
        val f1 = { v: Double -> String.format(java.util.Locale.ROOT, "%.1f", v) }
        for (r in calcs) {
            val k = c.root.find(r.circuitId) ?: continue
            val hasSockets = k.socketCount() > 0
            if (!r.loadOk && !hasSockets && r.inA != null) {
                val next = Standards.standardBreakers.firstOrNull { it >= r.ib } ?: 63
                out += Finding(
                    "IB_GT_IN", Severity.WARNING,
                    "${c.name(k).replaceFirstChar { it.uppercase() }}: расчётный ток Ib = ${f1(r.ib)} A больше номинала автомата ${r.inA} A — автомат будет срабатывать.",
                    k.id,
                    Fix("Установить $next A (сечение подобрать по Iz)") { root ->
                        root.update(k.id) { it.copy(ampere = next, cableSection = maxOf(it.cableSection ?: 0.0, Standards.minSectionFor(next))) }
                    },
                )
            }
            if (!r.dropOk) {
                val s = Calculations.sectionForDrop(project, r)
                out += Finding(
                    "VOLTAGE_DROP", Severity.ERROR,
                    "${c.name(k).replaceFirstChar { it.uppercase() }}: падение напряжения ${f1(r.cumulativeDropPct!!)} % > ${f1(r.dropLimitPct)} % " +
                        "(L = ${r.lengthM?.toInt()} м, Ib = ${f1(r.ib)} A, ${k.cableSection} мм²).",
                    k.id,
                    s?.let { sec -> Fix("Увеличить сечение до $sec мм²") { root -> root.update(k.id) { it.copy(cableSection = sec) } } },
                )
            }
            if (!r.tripOk) {
                val betterCurve = r.curve != "B" && r.ikMinA!! >= (r.inA ?: 0) * Calculations.magneticFactor("B")
                val sec = Calculations.sectionForTrip(project, r)
                out += Finding(
                    "SHORT_CIRCUIT", Severity.ERROR,
                    "${c.name(k).replaceFirstChar { it.uppercase() }}: ток КЗ в конце линии Ik,min ≈ ${r.ikMinA!!.toInt()} A меньше порога " +
                        "мгновенного отключения ${r.ikRequiredA!!.toInt()} A (кривая ${r.curve}, ${r.inA} A). Zs = ${String.format(java.util.Locale.ROOT, "%.2f", r.zsOhm)} Ω.",
                    k.id,
                    when {
                        betterCurve -> Fix("Автомат с кривой B") { root -> root.update(k.id) { it.copy(curve = "B") } }
                        sec != null -> Fix("Увеличить сечение до $sec мм²") { root -> root.update(k.id) { it.copy(cableSection = sec) } }
                        else -> null
                    },
                )
            }
        }
        val missing = calcs.count { it.lengthM == null }
        if (missing > 0 && calcs.isNotEmpty()) {
            out += Finding(
                "NO_LENGTH", Severity.INFO,
                "Для $missing из ${calcs.size} линий не указана длина кабеля — падение напряжения и ток КЗ для них не рассчитаны.",
                null,
            )
        }
        Calculations.phaseBalance(project)?.let { bal ->
            val txt = bal.entries.joinToString("; ") { (ph, v) -> "$ph ≈ ${f1(v.first)} A" }
            val max = bal.values.maxOf { it.first }; val min = bal.values.minOf { it.first }
            out += Finding(
                "PHASES", if (max > 0 && (c.root.ampere ?: 0) > 0 && max > c.root.ampere!!) Severity.WARNING else Severity.INFO,
                "Распределение по фазам (предложение): $txt. Разница ${f1(max - min)} A.",
                c.root.id,
            )
        }
        return out
    }

    // ------------------------------------------------------------------ earthing, short circuit, derating, switches

    private fun f1(v: Double) = String.format(java.util.Locale.ROOT, "%.1f", v)
    private fun f0(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else f1(v)

    /** Moves circuit [kringId] below a 30 mA RCD of its own board (found or created there). */
    private fun moveInto30InBoard(root: Block, kringId: String): Block {
        val board = root.ancestorsOf(kringId).lastOrNull { it.type == BlockType.VERDEELBORD } ?: root
        val existing = board.localDescendants().firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 1000) <= 30 }
        if (existing != null) return root.move(kringId, existing.id)
        val d = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 30mA", ampere = 40, sensitivityMa = 30, rcdType = "A")
        return root.insert(Boards.busNode(board).id, d).move(kringId, d.id)
    }

    /** TT network: resistance of the earth electrode and the touch voltage of every RCD. */
    private fun earthing(c: Ctx): List<Finding> {
        if (c.settings.earthing != "TT") return emptyList()
        val ra = c.settings.earthResistanceOhm ?: return listOf(
            Finding(
                "EARTH", Severity.INFO,
                "Сеть TT: укажите сопротивление заземления Ra (Свойства проекта) — от него зависят требования к УЗО.",
                null,
            )
        )
        val out = mutableListOf<Finding>()
        when {
            ra > Standards.EARTH_MAX_OHM -> out += Finding(
                "EARTH", Severity.ERROR,
                "Сопротивление заземления Ra = ${f0(ra)} Ω больше ${f0(Standards.EARTH_MAX_OHM)} Ω: заземлитель нужно улучшить " +
                    "(дополнительные электроды, кольцевой заземлитель) и измерить снова.",
                c.root.id,
            )
            ra > Standards.EARTH_OK_OHM -> {
                val bad = c.root.circuits().filter { !it.feedsBoardDirectly() && !c.has30(it) }
                if (bad.isNotEmpty()) {
                    val ids = bad.map { it.id }
                    out += Finding(
                        "EARTH_30MA", Severity.ERROR,
                        "Ra = ${f0(ra)} Ω (от ${f0(Standards.EARTH_OK_OHM)} до ${f0(Standards.EARTH_MAX_OHM)} Ω): все линии должны быть под УЗО 30 mA. " +
                            "Без 30 mA: ${bad.joinToString { c.names[it.id] ?: "?" }}.",
                        bad.first().id,
                        Fix("Перенести линии под УЗО 30 mA") { r -> ids.fold(r) { acc, id -> moveInto30InBoard(acc, id) } },
                    )
                }
            }
        }
        for (d in c.root.walk().filter { it.type == BlockType.DIFFERENTIEEL }) {
            val ma = d.sensitivityMa ?: continue
            val u = ra * ma / 1000.0
            if (u <= Standards.TOUCH_VOLTAGE_V) continue
            val ok = listOf(300, 100, 30).firstOrNull { ra * it / 1000.0 <= Standards.TOUCH_VOLTAGE_V && it < ma }
            out += Finding(
                "TOUCH_VOLTAGE", Severity.ERROR,
                "УЗО $ma mA: напряжение прикосновения Ra · IΔn = ${f0(ra)} Ω × ${ma / 1000.0} A = ${f1(u)} В больше ${f0(Standards.TOUCH_VOLTAGE_V)} В.",
                d.id,
                ok?.let { v -> Fix("Установить УЗО $v mA") { r -> r.update(d.id) { it.copy(sensitivityMa = v) } } },
            )
        }
        return out
    }

    private fun Block.feedsBoardDirectly() = children.any { it.type == BlockType.VERDEELBORD }

    /** Breaking capacity of every breaker against the highest fault current where it is installed. */
    private fun breakingCapacity(c: Ctx): List<Finding> {
        val calcs = Calculations.analyze(c.settings)
        if (calcs.isEmpty()) return emptyList()
        val out = mutableListOf<Finding>()
        for (r in calcs) {
            val k = c.root.find(r.circuitId) ?: continue
            val ikKa = (r.ikMaxA ?: continue) / 1000.0
            val need = Standards.breakingCapacityFor(ikKa)
            val fix = need?.let { v -> Fix("Автомат с Icn ${f0(v)} кА") { root -> root.update(k.id) { it.copy(breakingCapacityKa = v) } } }
            val name = c.name(k).replaceFirstChar { it.uppercase() }
            if (r.icnKa != null) {
                if (!r.breakingOk) out += Finding(
                    "BREAKING_CAPACITY", Severity.ERROR,
                    "$name: отключающая способность автомата Icn ${f0(r.icnKa)} кА меньше максимального тока КЗ в месте установки Ik,max ≈ ${f1(ikKa)} кА.",
                    k.id, fix,
                )
            } else if (ikKa > Standards.standardBreakingCapacities.first() + 1e-9) {
                out += Finding(
                    "BREAKING_CAPACITY", Severity.WARNING,
                    "$name: Ik,max ≈ ${f1(ikKa)} кА больше 3 кА — укажите отключающую способность автомата (нужно не менее ${need?.let { f0(it) } ?: "?"} кА).",
                    k.id, fix,
                )
            }
        }
        if (c.settings.ikMaxKa == null) out += Finding(
            "IK_MAX", Severity.INFO,
            "Максимальный ток КЗ на вводе не указан: принято ${f0(Standards.ASSUMED_IK_MAX_KA)} кА. Уточните у сетевой компании и укажите в свойствах проекта.",
            null,
        )
        return out
    }

    /** Breaker against the capacity of the cable corrected for its laying conditions. */
    private fun derated(c: Ctx): List<Finding> = Calculations.analyze(c.settings).mapNotNull { r ->
        if (r.deratedOk) return@mapNotNull null
        val k = c.root.find(r.circuitId) ?: return@mapNotNull null
        val method = Standards.InstallMethod.of(k.installMethod) ?: Standards.InstallMethod.BUIS
        val conditions = listOfNotNull(
            method.ru,
            (k.bundled ?: 1).takeIf { it > 1 }?.let { "в пучке: $it" },
            (k.ambientC ?: 30).takeIf { it != 30 }?.let { "$it °C" },
        ).joinToString(", ")
        val sec = Standards.sectionForDerated(k, r.inA ?: return@mapNotNull null)
        Finding(
            "CABLE_DERATED", Severity.ERROR,
            "${c.name(k).replaceFirstChar { it.uppercase() }}: автомат ${r.inA} A больше допустимого тока кабеля ${k.cableSection} мм² " +
                "с поправками Iz' ≈ ${f1(r.izCorrected!!)} A ($conditions).",
            k.id,
            sec?.let { s -> Fix("Увеличить сечение до $s мм²") { root -> root.update(k.id) { it.copy(cableSection = s) } } },
        )
    }

    /** A two-way switch needs a partner; an intermediate switch must sit between two two-way switches. */
    private fun twoWay(c: Ctx): List<Finding> {
        val out = mutableListOf<Finding>()
        for (sw in c.root.walk()) {
            if (!sw.type.isMultiWay) continue
            val parent = c.root.parentOf(sw.id)
            val circuit = c.ancestors(sw).lastOrNull { it.type == BlockType.AUTOMAAT }
            val where = circuit?.let { " (${c.name(it)})" } ?: ""
            if (sw.type == BlockType.WISSELSCHAKELAAR && parent?.type?.isMultiWay != true &&
                sw.descendants().none { it.type == BlockType.WISSELSCHAKELAAR }
            ) {
                out += Finding(
                    "TWO_WAY_PAIR", Severity.WARNING,
                    "Проходной выключатель$where без второго проходного выключателя: добавьте второй или замените на обычный.",
                    sw.id,
                    if (sw.children.none { it.type.isMultiWay }) Fix("Заменить на обычный выключатель") { r ->
                        r.update(sw.id) { it.copy(type = BlockType.SCHAKELAAR) }
                    } else null,
                )
            }
            if (sw.type == BlockType.KRUISSCHAKELAAR && sw.descendants().none { it.type == BlockType.WISSELSCHAKELAAR }) {
                out += Finding(
                    "INTERMEDIATE_SWITCH", Severity.WARNING,
                    "Перекрёстный выключатель$where должен стоять между двумя проходными: после него нужен проходной выключатель.",
                    sw.id,
                )
            }
        }
        return out
    }
}
