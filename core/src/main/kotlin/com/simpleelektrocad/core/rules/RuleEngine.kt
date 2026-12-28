package com.simpleelektrocad.core.rules

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.Sources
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
import com.simpleelektrocad.core.model.isKitRcd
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
import com.simpleelektrocad.core.i18n.label
import com.simpleelektrocad.core.i18n.tr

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
        out += sources(ctx)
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
            return if (b.type == BlockType.AUTOMAAT) tr("линия {0} (kring)", n ?: "?") else "${b.type.label}${n?.let { " ${it}" } ?: ""}"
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
        return top.children.firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 && !it.isKitRcd() }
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
        val existing = root.walk().filter { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 1000) <= 30 && !it.isKitRcd() }.toList()
        val pick = if (preferTypeA) existing.firstOrNull { it.rcdType == "A" || it.rcdType == "B" } else existing.firstOrNull()
        pick?.let { return root to it.id }
        val (r1, mainId) = ensureMainRcd(root)
        val d = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Differentieel 30mA (natte ruimtes)", ampere = 40, sensitivityMa = 30, rcdType = "A",
        )
        return r1.insert(mainId, d) to d.id
    }

    private fun moveIntoNew30(kringId: String) = Fix(tr("Перенести линию под УЗО 30 mA")) { root ->
        val (r, rcd) = ensure30mA(root)
        r.move(kringId, rcd)
    }

    // ------------------------------------------------------------------ rules

    private fun structure(c: Ctx): List<Finding> {
        val out = mutableListOf<Finding>()
        if (c.root.type != BlockType.AANSLUITING) {
            out += Finding("STRUCT_ROOT", Severity.ERROR, tr("Схема должна начинаться с ввода (Aansluiting)."), c.root.id)
        }
        for (p in c.root.walk()) {
            val allowed = BlockType.allowedChildren(p.type)
            for (ch in p.children) {
                if (ch.type in allowed) continue
                val fix = if (ch.type.isConsumer && p.type.category != com.simpleelektrocad.core.model.Category.CONSUMER) {
                    Fix(tr("Поместить «{0}» в отдельную линию (automaat)", ch.type.label)) { root ->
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
                    tr("«{0}» нельзя подключать непосредственно к «{1}». Потребители подключаются только через автомат (kring).", ch.type.label, p.type.label),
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
                tr("Главное УЗО (hoofddifferentieel) должно быть не более 300 mA (сейчас {0} mA).", s), main.id,
                Fix(tr("Установить 300 mA")) { r -> r.update(main.id) { it.copy(sensitivityMa = 300) } },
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
                tr("Линии без УЗО: {0}. AREI требует главное УЗО ≤300 mA на вводе.", bad.joinToString { c.names[it.id] ?: "?" }),
                bad.first().id,
                Fix(tr("Добавить главное УЗО 300 mA и перенести линии под него")) { root ->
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
        val why = if (outdoor) tr("наружная установка (улица, сад, терраса)") else if (wetRoom) tr("ванная комната / влажное помещение") else wetAppliance!!.type.label
        Finding(
            "WET_30MA", Severity.ERROR,
            tr("{0}: {1} — требуется УЗО 30 mA (AREI, natte ruimtes / buiten / wasmachine, droogkast, vaatwasser).", c.name(k).replaceFirstChar { it.uppercase() }, why),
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
                tr("{0}: ближе 0,60 м от раковины «{1}» — зона брызг: розетка с защитной крышкой (IP44), УЗО 30 mA; лучше отодвинуть.", what, sink.name), b.id)
            val (v, o) = WetZones.volumeAt(l, i.x, i.y) ?: continue
            val near = "${o.wet.label} «${o.name}»"
            val switch = b.type.isSwitch || b.type == BlockType.THERMOSTAAT
            val board = b.type == BlockType.VERDEELBORD || b.type == BlockType.AANSLUITING
            when {
                v == 0 -> {}
                (v == 1 || v == 2) && (b.type == BlockType.STOPCONTACT || switch || board) -> out += Finding("WET_VOLUME", Severity.ERROR,
                    tr("{0}: в объёме {1} ({2}) розетки, выключатели и щиты запрещены (AREI 7.01) — перенесите дальше {3} м от края.", what, v, near, fmt(WetZones.V2)), b.id)
                v == 1 && b.type.isLight -> out += Finding("WET_VOLUME", Severity.WARNING,
                    tr("{0}: светильник в объёме 1 ({1}) — только SELV ≤ 12 V, IPX4 (AREI 7.01).", what, near), b.id)
                v == 2 && b.type.isLight -> out += Finding("WET_VOLUME", Severity.INFO,
                    tr("{0}: светильник в объёме 2 ({1}) — класс II или SELV, не ниже IPX4.", what, near), b.id)
                v <= 2 -> out += Finding("WET_VOLUME", Severity.WARNING,
                    tr("{0}: в объёме {1} ({2}) — только стационарный аппарат, допущенный для этого объёма, IPX4, УЗО 30 mA.", what, v, near), b.id)
                v == 3 && b.type == BlockType.STOPCONTACT && !c.has30(b) -> out += Finding("WET_VOLUME", Severity.ERROR,
                    tr("{0}: розетка в объёме 3 ({1}) — нужна защита УЗО 30 mA.", what, near), b.id)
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
                    tr("Зарядная станция (laadpaal) в {0} должна быть защищена УЗО 30 mA типа A (с детекцией 6 mA DC) или B.", c.name(k)),
                    k.id, ownEvRcd(k.id),
                )
            )
            rcds.all { it.rcdType == "AC" } -> listOf(
                Finding(
                    "EV_RCD_TYPE", Severity.WARNING,
                    tr("Для laadpaal УЗО типа AC недостаточно — нужен тип B (или A, если станция сама отключается при 6 mA DC)."), rcds.first().id,
                    ownEvRcd(k.id),
                )
            )
            // one RCD per charging point (7.22.4.1)
            rcds.last().allConsumers().size > 1 -> listOf(
                Finding("EV_RCD_SHARED", Severity.WARNING,
                    tr("УЗО зарядной станции защищает и другие линии — по AREI 7.22.4 у каждой точки зарядки своё УЗО 30 mA."), rcds.last().id, ownEvRcd(k.id))
            )
            rcds.any { it.rcdType == "B" } && c.rcdAncestors(k).any { it.rcdType != "B" } -> listOf(
                Finding("EV_RCD_UPSTREAM", Severity.WARNING,
                    tr("УЗО типа B стоит за УЗО типа A: постоянный ток утечки может вывести УЗО типа A из строя. Поставьте УЗО типа B рядом с главным, как на рисунке 3.1 AREI."),
                    rcds.first { it.rcdType == "B" }.id, ownEvRcd(k.id))
            )
            else -> emptyList()
        }
    }

    /** Puts the circuit of a charging point behind an RCD 30 mA type B of its own, beside the main RCD. */
    private fun ownEvRcd(kringId: String) = Fix(tr("Своё УЗО 30 mA тип B рядом с главным")) { root ->
        val k = root.find(kringId) ?: return@Fix root
        val host = com.simpleelektrocad.core.model.Macros.kitHost(root, kringId)
        val rcd = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel laadpaal", ampere = maxOf(40, k.ampere ?: 0).let { a -> Standards.standardRcdAmpere.first { it >= a } },
            sensitivityMa = 30, rcdType = "B", poles = if (k.poles >= 3) 4 else 2, children = listOf(k))
        // the RCD that only served this circuit goes with it
        var r = root.remove(kringId)
        root.ancestorsOf(kringId).lastOrNull { it.type == BlockType.DIFFERENTIEEL }?.let { old -> if (r.find(old.id)?.children?.isEmpty() == true) r = r.remove(old.id) }
        r.insert(host.id, rcd)
    }

    /** Solar panels, inverter and battery (AREI 7.112 and tabel 2.23, H). */
    private fun sources(c: Ctx): List<Finding> {
        val out = mutableListOf<Finding>()
        val inverters = c.root.walk().filter { it.type == BlockType.OMVORMER }.toList()
        for (b in c.root.walk().filter { it.type.isDcSource }) {
            if (c.ancestors(b).none { it.type == BlockType.OMVORMER }) out += Finding("PV_NO_INVERTER", Severity.ERROR,
                tr("«{0}» подключается к сети только через инвертор.", b.type.label), b.id,
                Fix(tr("Добавить инвертор")) { r ->
                    val node = r.find(b.id) ?: return@Fix r
                    r.update(b.id) { Block.create(BlockType.OMVORMER).copy(room = node.room, poles = node.poles, children = listOf(node)) }
                })
            val missing = if (b.type == BlockType.ZONNEPANELEN) b.peakPowerW == null else b.capacityKwh == null
            if (missing) out += Finding("PV_DATA", Severity.INFO,
                if (b.type == BlockType.ZONNEPANELEN) tr("Солнечные панели: укажите число панелей и мощность одной (Wp) — AREI требует их на схеме и в протоколе.")
                else tr("Домашняя батарея: укажите ёмкость в kWh."), b.id)
        }
        if (inverters.isEmpty()) return out
        val kva = inverters.sumOf { it.effectivePowerW } / 1000.0
        if (kva > 10) out += Finding("PV_10KVA", Severity.WARNING,
            tr("Инверторы вместе {0} kVA: глава 7.112 AREI действует до 10 kVA. Выше этого предела уточните условия Synergrid C10/11 у сетевого оператора.", fmt(kva)), inverters.first().id)
        for (i in inverters) {
            val peak = Sources.peakW(i)
            val fits = Sources.inverterPowerW(i)
            if (fits != null && peak > i.effectivePowerW * Sources.TOO_STRONG) out += Finding("PV_POWER", Severity.WARNING,
                tr("Панели дают до {0} kWp, а инвертор рассчитан на {1} kVA: часть мощности пропадёт, и ток линии посчитан по инвертору.", fmt(peak / 1000.0), fmt(i.effectivePowerW / 1000.0)), i.id,
                Fix(tr("Подобрать инвертор по панелям: {0} kVA", fmt(fits / 1000.0))) { r -> r.update(i.id) { it.copy(powerW = null) } })
            for (s in i.descendants().filter { it.type == BlockType.ZONNEPANELEN }) {
                val v = s.dcVolt ?: continue; val max = i.dcVolt ?: continue
                if (v > max) out += Finding("PV_VOLT", Severity.ERROR,
                    tr("Цепочка панелей даёт до {0} V, а инвертор выдерживает {1} V и выйдет из строя. Разделите панели на две цепочки.", v, max), s.id)
            }
            if (i.children.isEmpty()) out += Finding("PV_EMPTY", Severity.WARNING, tr("К инвертору не подключены ни панели, ни батарея."), i.id)
            if (i.descendants().any { it.type == BlockType.ZONNEPANELEN } && i.descendants().none { it.type == BlockType.DC_SCHEIDER })
                out += Finding("PV_DC_SWITCH", Severity.INFO, tr("Инвертор: не показан выключатель постоянного тока (DC). Если он встроен в инвертор, это нормально."), i.id)
        }
        out += Finding("PV_SIGNS", Severity.INFO,
            tr("Солнечная установка (AREI 7.112): заземлите рамы панелей (от 2,5 мм² с защитой, от 4 мм² без неё), промаркируйте провода DC и AC, повесьте таблички «Niet onderbreken bij belasting» и «Elektrische installatie altijd onder spanning»."),
            inverters.first().id)
        return out
    }

    private fun cableVsBreaker(c: Ctx): List<Finding> = c.root.circuits().mapNotNull { k ->
        val a = k.ampere ?: return@mapNotNull Finding(
            "NO_AMPERE", Severity.ERROR, tr("{0}: не указан номинал автомата.", c.name(k)), k.id,
            Fix(tr("Установить 16 A")) { r -> r.update(k.id) { it.copy(ampere = 16) } },
        )
        val s = k.cableSection ?: return@mapNotNull Finding(
            "NO_SECTION", Severity.ERROR, tr("{0}: не указано сечение кабеля.", c.name(k)), k.id,
            Fix(tr("Установить {0} мм²", Standards.minSectionFor(a))) { r -> r.update(k.id) { it.copy(cableSection = Standards.minSectionFor(a)) } },
        )
        val max = Standards.maxAmpere(s) ?: return@mapNotNull null
        if (a <= max) return@mapNotNull null
        val need = Standards.minSectionFor(a)
        Finding(
            "CABLE_OVERLOAD", Severity.ERROR,
            tr("{0}: автомат {1} A слишком велик для кабеля {2} мм² (макс. {3} A). Кабель не защищён от перегрузки.", c.name(k), a, s, max),
            k.id,
            Fix(tr("Увеличить сечение до {0} мм²", need)) { r -> r.update(k.id) { it.copy(cableSection = need) } },
        )
    }

    private fun socketCircuits(c: Ctx): List<Finding> = c.root.circuits().flatMap { k ->
        val n = k.socketCount()
        if (n == 0) return@flatMap emptyList()
        val out = mutableListOf<Finding>()
        val maxSockets = c.profile.maxSocketsPerCircuit
        if (n > maxSockets) {
            val who = if (maxSockets < Standards.MAX_SOCKETS_PER_CIRCUIT) tr("профиль «{0}» допускает", c.profile.name) else tr("AREI допускает")
            out += Finding(
                "MAX_8_SOCKETS", Severity.ERROR,
                tr("{0}: {1} розеток — {2} максимум {3} на линию.", c.name(k).replaceFirstChar { it.uppercase() }, n, who, maxSockets),
                k.id, Fix(tr("Разделить на несколько линий")) { r -> splitSockets(r, k.id, maxSockets) },
            )
        }
        val s = k.cableSection
        val minS = c.profile.minSocketSection
        if (s != null && s < minS) {
            out += Finding(
                "SOCKET_SECTION", Severity.ERROR,
                tr("{0}: линия с розетками должна иметь сечение не менее {1} мм².", c.name(k).replaceFirstChar { it.uppercase() }, minS),
                k.id, Fix(tr("Установить {0} мм²", minS)) { r -> r.update(k.id) { it.copy(cableSection = minS) } },
            )
        }
        val a = k.ampere
        val maxA = c.profile.maxSocketAmpere
        if (a != null && a > maxA && k.consumers().all { it.type == BlockType.STOPCONTACT }) {
            out += Finding(
                "SOCKET_AMPERE", Severity.ERROR,
                tr("{0}: розеточная линия — максимум {1} A (сейчас {2} A).", c.name(k).replaceFirstChar { it.uppercase() }, maxA, a),
                k.id, Fix(tr("Установить {0} A", maxA)) { r -> r.update(k.id) { it.copy(ampere = maxA) } },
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
        // an inverter with its panels and battery counts as one appliance
        val cons = k.consumers().filter { b -> !b.type.isDcSource || c.ancestors(b).none { it.type == BlockType.OMVORMER } }
        if (cons.size <= 1) return@flatMap emptyList()
        cons.filter { it.type.needsDedicatedCircuit }.map { app ->
            Finding(
                "DEDICATED", Severity.WARNING,
                tr("«{0}» в {1} делит линию с другими потребителями. Для мощных приборов нужна отдельная линия.", app.type.label, c.name(k)),
                app.id,
                Fix(tr("Вынести «{0}» в отдельную линию", app.type.label)) { r ->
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
            tr("{0}: для «{1}» обычно нужен автомат {2} A и кабель {3} мм² (сейчас {4} A).", c.name(k).replaceFirstChar { it.uppercase() }, app.type.label, a, s, cur),
            k.id,
            Fix(tr("Установить {0} A / {1} мм²", a, s)) { r ->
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
                    tr("{0}: {1} A больше, чем вышестоящий «{2}» ({3} A).", c.name(b).replaceFirstChar { it.uppercase() }, a, upstream.type.label, ua),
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
                    tr("УЗО {0} mA ({1} A) меньше, чем автомат ниже по схеме ({2} A).", d.sensitivityMa ?: "?", ia, maxBreaker),
                    d.id, Fix(tr("Установить УЗО {0} A", next)) { r -> r.update(d.id) { it.copy(ampere = next) } },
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
            tr("{0} без потребителей.", c.name(b).replaceFirstChar { it.uppercase() }), b.id,
            Fix(tr("Удалить пустой блок")) { r -> r.remove(b.id) },
        )
    }.toList()

    private fun load(c: Ctx): List<Finding> {
        val cons = c.root.allConsumers().filter { !it.type.isSource }
        if (cons.isEmpty()) return emptyList()
        val installed = cons.sumOf { it.effectivePowerW }
        // Simultaneity: the largest appliance 100 %, the second 50 %, other big appliances 25 %,
        // lights 70 %, sockets 10 %, small fixed consumers 50 %.
        val big = cons.filter { it.type.needsDedicatedCircuit }.map { it.effectivePowerW.toDouble() }.sortedDescending()
        val bigDemand = big.mapIndexed { i, w -> w * when (i) { 0 -> 1.0; 1 -> 0.5; else -> 0.25 } }.sum()
        val demand = bigDemand + cons.filterNot { it.type.needsDedicatedCircuit }.sumOf {
            it.effectivePowerW * when (it.type) {
                BlockType.STOPCONTACT -> 0.1
                else -> if (it.type.isLight) 0.7 else 0.5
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
                tr("Расчётная нагрузка ≈ {0} кВт — {1} % от ввода {2} кВт: профиль «{3}» требует запас {4} %.", kw(demand), pct, kw(capacity), c.profile.name, reserve),
                c.root.id,
            )
        )
        return if (demand > capacity) listOf(
            Finding(
                "LOAD", Severity.WARNING,
                tr("Расчётная нагрузка ≈ {0} кВт превышает мощность ввода {1} кВт ({2} %). Рассмотрите больший ввод, трёхфазное подключение или динамическое управление нагрузкой (laadpaal).", kw(demand), kw(capacity), pct),
                c.root.id,
            )
        ) else listOf(
            Finding(
                "LOAD", Severity.INFO,
                tr("Установленная мощность {0} кВт, расчётная ≈ {1} кВт — {2} % от ввода ({3} кВт).", kw(installed.toDouble()), kw(demand), pct, kw(capacity)),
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
                    tr("{0}: расчётный ток Ib = {1} A больше номинала автомата {2} A — автомат будет срабатывать.", c.name(k).replaceFirstChar { it.uppercase() }, f1(r.ib), r.inA),
                    k.id,
                    Fix(tr("Установить {0} A (сечение подобрать по Iz)", next)) { root ->
                        root.update(k.id) { it.copy(ampere = next, cableSection = maxOf(it.cableSection ?: 0.0, Standards.minSectionFor(next))) }
                    },
                )
            }
            if (!r.dropOk) {
                val s = Calculations.sectionForDrop(project, r)
                out += Finding(
                    "VOLTAGE_DROP", Severity.ERROR,
                    tr("{0}: падение напряжения {1} % > {2} % ", c.name(k).replaceFirstChar { it.uppercase() }, f1(r.cumulativeDropPct!!), f1(r.dropLimitPct)) +
                        tr("(L = {0} м, Ib = {1} A, {2} мм²).", r.lengthM?.toInt(), f1(r.ib), k.cableSection),
                    k.id,
                    s?.let { sec -> Fix(tr("Увеличить сечение до {0} мм²", sec)) { root -> root.update(k.id) { it.copy(cableSection = sec) } } },
                )
            }
            if (!r.tripOk) {
                val betterCurve = r.curve != "B" && r.ikMinA!! >= (r.inA ?: 0) * Calculations.magneticFactor("B")
                val sec = Calculations.sectionForTrip(project, r)
                out += Finding(
                    "SHORT_CIRCUIT", Severity.ERROR,
                    tr("{0}: ток КЗ в конце линии Ik,min ≈ {1} A меньше порога ", c.name(k).replaceFirstChar { it.uppercase() }, r.ikMinA!!.toInt()) +
                        tr("мгновенного отключения {0} A (кривая {1}, {2} A). Zs = {3} Ω.", r.ikRequiredA!!.toInt(), r.curve, r.inA, String.format(java.util.Locale.ROOT, "%.2f", r.zsOhm)),
                    k.id,
                    when {
                        betterCurve -> Fix(tr("Автомат с кривой B")) { root -> root.update(k.id) { it.copy(curve = "B") } }
                        sec != null -> Fix(tr("Увеличить сечение до {0} мм²", sec)) { root -> root.update(k.id) { it.copy(cableSection = sec) } }
                        else -> null
                    },
                )
            }
        }
        out += cableLengths(c)
        val missing = calcs.count { it.lengthM == null }
        if (missing > 0 && calcs.isNotEmpty()) {
            out += Finding(
                "NO_LENGTH", Severity.INFO,
                tr("Для {0} из {1} линий не указана длина кабеля — падение напряжения и ток КЗ для них не рассчитаны.", missing, calcs.size),
                null,
            )
        }
        Calculations.phaseBalance(project)?.let { bal ->
            val txt = bal.entries.joinToString("; ") { (ph, v) -> "${ph} ≈ ${f1(v.first)} A" }
            val max = bal.values.maxOf { it.first }; val min = bal.values.minOf { it.first }
            out += Finding(
                "PHASES", if (max > 0 && (c.root.ampere ?: 0) > 0 && max > c.root.ampere!!) Severity.WARNING else Severity.INFO,
                tr("Распределение по фазам (предложение): {0}. Разница {1} A.", txt, f1(max - min)),
                c.root.id,
            )
        }
        return out
    }

    /** The length in the schema against the cable on the floor plan: ΔU and Ik are only right with the real length. */
    private fun cableLengths(c: Ctx): List<Finding> = c.root.circuits().flatMap { k ->
        val m = CableRoutes.measure(c.settings, k.id) ?: return@flatMap emptyList()
        val name = c.name(k).replaceFirstChar { it.uppercase() }
        listOfNotNull(
            if (CableRoutes.tooShort(k.cableLengthM, m)) Finding(
                "CABLE_LENGTH", Severity.WARNING,
                tr("{0}: в схеме указано {1} м кабеля, а на плане до самой дальней точки {2} м. Падение напряжения и ток КЗ посчитаны для слишком короткого кабеля.", name, f0(k.cableLengthM!!), f0(m.farthestM)),
                k.id,
                Fix(tr("Записать длину с плана: {0} м", f0(m.farthestM))) { root -> root.update(k.id) { it.copy(cableLengthM = m.farthestM) } },
            ) else null,
            if (m.missing > 0) Finding(
                "CABLE_OPEN", Severity.INFO,
                tr("{0}: на плане кабель не доведён до точек: {1}. Длина посчитана без них.", name, m.missing), k.id,
            ) else null,
        )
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
                tr("Сеть TT: укажите сопротивление заземления Ra (Свойства проекта) — от него зависят требования к УЗО."),
                null,
            )
        )
        val out = mutableListOf<Finding>()
        when {
            ra > Standards.EARTH_MAX_OHM -> out += Finding(
                "EARTH", Severity.ERROR,
                tr("Сопротивление заземления Ra = {0} Ω больше {1} Ω: заземлитель нужно улучшить ", f0(ra), f0(Standards.EARTH_MAX_OHM)) +
                    tr("(дополнительные электроды, кольцевой заземлитель) и измерить снова."),
                c.root.id,
            )
            ra > Standards.EARTH_OK_OHM -> {
                val bad = c.root.circuits().filter { !it.feedsBoardDirectly() && !c.has30(it) }
                if (bad.isNotEmpty()) {
                    val ids = bad.map { it.id }
                    out += Finding(
                        "EARTH_30MA", Severity.ERROR,
                        tr("Ra = {0} Ω (от {1} до {2} Ω): все линии должны быть под УЗО 30 mA. ", f0(ra), f0(Standards.EARTH_OK_OHM), f0(Standards.EARTH_MAX_OHM)) +
                            tr("Без 30 mA: {0}.", bad.joinToString { c.names[it.id] ?: "?" }),
                        bad.first().id,
                        Fix(tr("Перенести линии под УЗО 30 mA")) { r -> ids.fold(r) { acc, id -> moveInto30InBoard(acc, id) } },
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
                tr("УЗО {0} mA: напряжение прикосновения Ra · IΔn = {1} Ω × {2} A = {3} В больше {4} В.", ma, f0(ra), ma / 1000.0, f1(u), f0(Standards.TOUCH_VOLTAGE_V)),
                d.id,
                ok?.let { v -> Fix(tr("Установить УЗО {0} mA", v)) { r -> r.update(d.id) { it.copy(sensitivityMa = v) } } },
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
            val fix = need?.let { v -> Fix(tr("Автомат с Icn {0} кА", f0(v))) { root -> root.update(k.id) { it.copy(breakingCapacityKa = v) } } }
            val name = c.name(k).replaceFirstChar { it.uppercase() }
            if (r.icnKa != null) {
                if (!r.breakingOk) out += Finding(
                    "BREAKING_CAPACITY", Severity.ERROR,
                    tr("{0}: отключающая способность автомата Icn {1} кА меньше максимального тока КЗ в месте установки Ik,max ≈ {2} кА.", name, f0(r.icnKa), f1(ikKa)),
                    k.id, fix,
                )
            } else if (ikKa > Standards.standardBreakingCapacities.first() + 1e-9) {
                out += Finding(
                    "BREAKING_CAPACITY", Severity.WARNING,
                    tr("{0}: Ik,max ≈ {1} кА больше 3 кА — укажите отключающую способность автомата (нужно не менее {2} кА).", name, f1(ikKa), need?.let { f0(it) } ?: "?"),
                    k.id, fix,
                )
            }
        }
        if (c.settings.ikMaxKa == null) out += Finding(
            "IK_MAX", Severity.INFO,
            tr("Максимальный ток КЗ на вводе не указан: принято {0} кА. Уточните у сетевой компании и укажите в свойствах проекта.", f0(Standards.ASSUMED_IK_MAX_KA)),
            null,
        )
        return out
    }

    /** Breaker against the capacity of the cable corrected for its laying conditions. */
    private fun derated(c: Ctx): List<Finding> = Calculations.analyze(c.settings).mapNotNull { r ->
        if (r.deratedOk) return@mapNotNull null
        val k = c.root.find(r.circuitId) ?: return@mapNotNull null
        val method = Standards.InstallMethod.of(k.installMethod) ?: Standards.InstallMethod.DEFAULT
        val conditions = listOfNotNull(
            method.label,
            (k.bundled ?: 1).takeIf { it > 1 }?.let { tr("в пучке: {0}", it) },
            (k.ambientC ?: 30).takeIf { it != 30 }?.let { "${it} °C" },
        ).joinToString(", ")
        val sec = Standards.sectionForDerated(k, r.inA ?: return@mapNotNull null)
        Finding(
            "CABLE_DERATED", Severity.ERROR,
            tr("{0}: автомат {1} A больше допустимого тока кабеля {2} мм² ", c.name(k).replaceFirstChar { it.uppercase() }, r.inA, k.cableSection) +
                tr("с поправками Iz' ≈ {0} A ({1}).", f1(r.izCorrected!!), conditions),
            k.id,
            sec?.let { s -> Fix(tr("Увеличить сечение до {0} мм²", s)) { root -> root.update(k.id) { it.copy(cableSection = s) } } },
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
                    tr("Проходной выключатель{0} без второго проходного выключателя: добавьте второй или замените на обычный.", where),
                    sw.id,
                    if (sw.children.none { it.type.isMultiWay }) Fix(tr("Заменить на обычный выключатель")) { r ->
                        r.update(sw.id) { it.copy(type = BlockType.SCHAKELAAR) }
                    } else null,
                )
            }
            if (sw.type == BlockType.KRUISSCHAKELAAR && sw.descendants().none { it.type == BlockType.WISSELSCHAKELAAR }) {
                out += Finding(
                    "INTERMEDIATE_SWITCH", Severity.WARNING,
                    tr("Перекрёстный выключатель{0} должен стоять между двумя проходными: после него нужен проходной выключатель.", where),
                    sw.id,
                )
            }
        }
        return out
    }
}
