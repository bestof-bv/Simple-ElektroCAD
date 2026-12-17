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
        check(r, project.networkImpedanceOhm).map { f ->
            f.copy(rootId = r.id, message = if (project.hasSeveralSupplies) "[${project.titleOf(r)}] ${f.message}" else f.message)
        }
    }

    fun check(root: Block, networkImpedanceOhm: Double = 0.3): List<Finding> {
        val ctx = Ctx(root, networkImpedanceOhm)
        val out = mutableListOf<Finding>()
        out += structure(ctx)
        out += mainRcd(ctx)
        out += unprotected(ctx)
        out += wet30mA(ctx)
        out += evCharger(ctx)
        out += cableVsBreaker(ctx)
        out += socketCircuits(ctx)
        out += dedicated(ctx)
        out += applianceRating(ctx)
        out += selectivity(ctx)
        out += empty(ctx)
        out += load(ctx)
        out += calculations(ctx)
        return out.sortedBy { it.severity.ordinal }
    }

    /**
     * Applies fixes one at a time (re-checking after each) until no fixable ERROR/WARNING remains.
     * Each (rule, block) pair is tried a bounded number of times, so the loop always terminates.
     */
    fun autoFix(root: Block, includeWarnings: Boolean = true, maxSteps: Int = 200, networkImpedanceOhm: Double = 0.3): Block {
        var current = root
        val attempts = HashMap<String, Int>()
        repeat(maxSteps) {
            val next = check(current, networkImpedanceOhm).firstOrNull { f ->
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

    private class Ctx(val root: Block, val zNet: Double) {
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
        val wetRoom = k.rooms().any { Standards.isWetRoom(it) }
        val wetAppliance = k.consumers().firstOrNull { it.type.needs30mA && it.type != BlockType.LAADPAAL }
        if ((!wetRoom && wetAppliance == null) || c.has30(k)) return@mapNotNull null
        val why = if (wetRoom) "ванная комната / влажное помещение" else wetAppliance!!.type.ru
        Finding(
            "WET_30MA", Severity.ERROR,
            "${c.name(k).replaceFirstChar { it.uppercase() }}: $why — требуется УЗО 30 mA (AREI, natte ruimtes / wasmachine, droogkast, vaatwasser).",
            k.id, moveIntoNew30(k.id),
        )
    }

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
        if (n > Standards.MAX_SOCKETS_PER_CIRCUIT) {
            out += Finding(
                "MAX_8_SOCKETS", Severity.ERROR,
                "${c.name(k).replaceFirstChar { it.uppercase() }}: $n розеток — AREI допускает максимум ${Standards.MAX_SOCKETS_PER_CIRCUIT} на линию.",
                k.id, Fix("Разделить на несколько линий") { r -> splitSockets(r, k.id) },
            )
        }
        val s = k.cableSection
        if (s != null && s < Standards.MIN_SOCKET_SECTION) {
            out += Finding(
                "SOCKET_SECTION", Severity.ERROR,
                "${c.name(k).replaceFirstChar { it.uppercase() }}: линия с розетками должна иметь сечение не менее 2,5 мм².",
                k.id, Fix("Установить 2,5 мм²") { r -> r.update(k.id) { it.copy(cableSection = 2.5) } },
            )
        }
        val a = k.ampere
        if (a != null && a > Standards.MAX_SOCKET_AMPERE && k.consumers().all { it.type == BlockType.STOPCONTACT }) {
            out += Finding(
                "SOCKET_AMPERE", Severity.ERROR,
                "${c.name(k).replaceFirstChar { it.uppercase() }}: розеточная линия — максимум 20 A (сейчас $a A).",
                k.id, Fix("Установить 20 A") { r -> r.update(k.id) { it.copy(ampere = 20) } },
            )
        }
        out
    }

    /** Moves sockets beyond the 8th into a new circuit placed right after the original one. */
    fun splitSockets(root: Block, kringId: String): Block {
        val k = root.find(kringId) ?: return root
        var total = 0
        val keep = mutableListOf<Block>()
        val moved = mutableListOf<Block>()
        for (ch in k.children) {
            if (ch.type != BlockType.STOPCONTACT) { keep += ch; continue }
            val free = Standards.MAX_SOCKETS_PER_CIRCUIT - total
            when {
                ch.count <= free -> { keep += ch; total += ch.count }
                free > 0 -> {
                    keep += ch.copy(count = free)
                    moved += ch.copy(id = newId(), count = ch.count - free)
                    total = Standards.MAX_SOCKETS_PER_CIRCUIT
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
        val project = Project(root = c.root, networkImpedanceOhm = c.zNet)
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
}
