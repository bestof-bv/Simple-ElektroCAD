package com.simpleelektrocad.core.model

import com.simpleelektrocad.core.ai.SchemaGenerator
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.i18n.tr

/** Built-in example projects (fictitious data). */
object Examples {

    data class Example(val title: String, val description: String, val build: () -> Project)

    /** Built on each call: the titles follow the interface language. */
    val all: List<Example> get() = run {
        listOf(
            Example(tr("Квартирный дом: общий щит + щит квартиры"), tr("ALGEMEEN BORD 3x230V с фидерами на щиты квартир, подщит APP_ZOLDER")) { apartmentBuilding() },
            Example(tr("Частный дом (сгенерирован ИИ)"), tr("Кухня, ванная, гостиная, спальни, гараж с зарядкой")) { house() },
            Example(tr("Ошибки для проверки"), tr("Схема с типичными ошибками: 10 розеток, тонкий кабель, нет 30 mA, длинная линия")) { withErrors() },
            Example(tr("Дом с планом помещений"), tr("Situatieschema этажа: комнаты, розетки, свет, проходные выключатели в коридоре; заземление TT 22 Ω")) { houseWithPlan() },
            Example(tr("Дом с солнечными панелями, батареей и зарядкой"), tr("3N~400 V: гибридный инвертор 8 kVA, две цепочки панелей, батарея 10 kWh, зарядная станция 11 kW за своим УЗО типа B, домотика")) { solarHouse() },
        )
    }

    /** Solar panels, a hybrid inverter with a battery and a charging point, each with its own RCD beside the main one. */
    fun solarHouse(): Project {
        fun dev(t: BlockType, room: String) = Block.create(t).copy(room = room)
        fun circuit(a: Int, s: Double, len: Double, label: String, vararg c: Block) = k(a, 2, "XVB", s, 3, len, label, *c)
        val pv = Macros.kit(Macros.Kit.PV_BATTERY, 4)
        val ac = pv.children.single()
        val inverter = ac.children.single()
        // two strings, east and west, each with its DC switch and surge protection
        fun string(name: String, n: Int) = inverter.children.first().let { sw ->
            fun copyOf(b: Block): Block = b.copy(id = newId(), children = b.children.map(::copyOf),
                label = if (b.type == BlockType.ZONNEPANELEN) name else b.label, room = if (b.type == BlockType.ZONNEPANELEN) "Dak" else "",
                panels = if (b.type == BlockType.ZONNEPANELEN) n else null, dcVolt = if (b.type == BlockType.ZONNEPANELEN) n * 40 else null)
            copyOf(sw)
        }
        val solar = pv.copy(children = listOf(ac.copy(cableLengthM = 8.0, children = listOf(
            inverter.copy(room = "Garage", children = listOf(string("Oost", 10), string("West", 8), inverter.children.last())),
        ))))
        val ev = Macros.kit(Macros.Kit.EV, 4).let { r -> r.copy(children = r.children.map { it.copy(cableLengthM = 14.0, installMethod = "OPBOUW", children = it.children.map { l -> l.copy(room = "Oprit") }) }) }
        val smart = Block.create(BlockType.SCHAKELAAR).copy(room = "Living", smart = listOf(SmartControl.LOCAL, SmartControl.WIRELESS), children = listOf(lp(3, "Living")))
        val outside = Block.create(BlockType.SCHAKELAAR).copy(room = "Oprit", smart = listOf(SmartControl.PROGRAMMED, SmartControl.DETECTION), children = listOf(Block.create(BlockType.WANDLICHTPUNT).copy(room = "Oprit", count = 2)))
        val wet = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 30mA", ampere = 40, sensitivityMa = 30, rcdType = "A", poles = 2, children = listOf(
            circuit(20, 2.5, 12.0, "Badkamer", sc(2, "Badkamer"), sw(lp(2, "Badkamer"))),
            circuit(20, 2.5, 10.0, "Wasmachine", dev(BlockType.WASMACHINE, "Berging")),
            circuit(16, 1.5, 16.0, "Buiten", outside),
        ))
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel", ampere = 40, sensitivityMa = 300, rcdType = "A", poles = 4, children = listOf(
            circuit(20, 2.5, 14.0, "Keuken", sc(6, "Keuken")),
            circuit(20, 2.5, 18.0, "Living", sc(6, "Living"), Block.create(BlockType.STOPCONTACT).copy(room = "Living", smart = listOf(SmartControl.WIRELESS, SmartControl.PROGRAMMED))),
            circuit(16, 1.5, 20.0, "Verlichting", smart, sw(lp(1, "Hal")), sw(lp(2, "Slaapkamer"))),
            k(16, 4, "XVB", 2.5, 5, 9.0, "Kookplaat", dev(BlockType.KOOKFORNUIS, "Keuken").copy(poles = 4)),
            wet,
        ))
        val root = Block.create(BlockType.AANSLUITING).copy(label = "TELLER", ampere = 40, poles = 4, cableType = "EXVB", cableSection = 10.0, cableLengthM = 6.0,
            children = listOf(main, solar, ev))
        return Project(name = "Woning met zonnepanelen", address = "Voorbeeldstraat 2, 9000 Gent", client = "Fictieve klant", root = root, earthResistanceOhm = 18.0, ikMaxKa = 3.0)
    }

    private fun k(a: Int, poles: Int, cable: String, sec: Double, cores: Int, len: Double? = null, label: String = "", vararg c: Block) =
        Block.create(BlockType.AUTOMAAT).copy(ampere = a, poles = poles, cableType = cable, cableSection = sec, cableCores = cores,
            cableLengthM = len, label = label, children = c.toList())

    private fun sc(n: Int = 1, room: String = "") = Block.create(BlockType.STOPCONTACT).copy(count = n, room = room)
    private fun lp(n: Int = 1, room: String = "") = Block.create(BlockType.LICHTPUNT).copy(count = n, room = room)
    private fun sw(vararg c: Block) = Block.create(BlockType.SCHAKELAAR).copy(children = c.toList())
    private fun tl(vararg c: Block) = Block.create(BlockType.TELERUPTOR).copy(children = c.toList())
    private fun dev(t: BlockType, room: String = "") = Block.create(t).copy(room = room)

    /**
     * A ground floor drawn on the plan: the circuits exist first (empty), every device is then placed on the plan,
     * so schema and plan describe the same installation.
     */
    fun houseWithPlan(): Project {
        val keuken = k(20, 2, "XVB", 2.5, 3, 14.0, "Keuken").copy(breakingCapacityKa = 3.0)
        val living = k(20, 2, "XVB", 2.5, 3, 18.0, "Living").copy(breakingCapacityKa = 3.0)
        val licht = k(16, 2, "XVB", 1.5, 3, 22.0, "Verlichting").copy(breakingCapacityKa = 3.0)
        val oven = k(20, 2, "XVB", 2.5, 3, 12.0, "", dev(BlockType.OVEN, "Keuken")).copy(breakingCapacityKa = 3.0)
        val bad = k(16, 2, "XVB", 2.5, 3, 16.0, "Badkamer").copy(breakingCapacityKa = 3.0, installMethod = "BUIS", bundled = 2)
        val was = k(20, 2, "XVB", 2.5, 3, 10.0, "", dev(BlockType.WASMACHINE, "Badkamer")).copy(breakingCapacityKa = 3.0)
        val root = Block.create(BlockType.AANSLUITING).copy(
            label = "TELLER", ampere = 40, cableType = "EXVB", cableSection = 10.0,
            children = listOf(
                Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel", ampere = 40, sensitivityMa = 300, rcdType = "A", children = listOf(
                    keuken, living, licht, oven,
                    Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 30mA", ampere = 40, sensitivityMa = 30, rcdType = "A",
                        children = listOf(bad, was)),
                )),
            ),
        )
        var p = Project(
            name = "Woning met situatieschema", address = "Voorbeeldstraat 1, 9000 Gent", client = "Fictieve klant",
            earthResistanceOhm = 22.0, ikMaxKa = 3.0, root = root,
        )
        p = Plans.addLevel(p, "Gelijkvloers")
        val lvl = p.plan.levels.single().id
        for ((name, w, h) in listOf(Triple("Keuken", 4.0, 3.5), Triple("Living", 6.0, 4.5), Triple("Hal", 2.0, 4.5), Triple("Badkamer", 3.0, 2.5))) {
            p = Plans.addRoom(p, lvl, name, w, h).first
        }
        // the bedroom lies behind the kitchen, in a second row
        val (withBed, bed) = Plans.addRoom(p, lvl, "Slaapkamer", 4.0, 3.5)
        p = Plans.updateRoom(withBed, lvl, bed!!.copy(x = 0.0, y = 3.5))
        // doors and windows
        fun open(room: String, vararg o: PlanOpening) {
            val r = p.plan.levels.single().rooms.first { it.name == room }
            p = Plans.updateRoom(p, lvl, r.copy(openings = r.openings + o))
        }
        open("Keuken", PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.N, offset = 1.2, width = 1.6),
            PlanOpening(side = WallSide.E, offset = 1.6, width = 0.9))
        open("Living", PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.N, offset = 1.6, width = 2.4),
            PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.S, offset = 2.5, width = 2.4))
        open("Hal", PlanOpening(side = WallSide.S, offset = 0.9, width = 0.9),
            PlanOpening(side = WallSide.W, offset = 1.6, width = 0.9))
        open("Badkamer", PlanOpening(side = WallSide.W, offset = 0.9, width = 0.8),
            PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.E, offset = 0.8, width = 0.9))
        open("Slaapkamer", PlanOpening(side = WallSide.E, offset = 0.1, width = 0.8),
            PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.W, offset = 1.0, width = 1.4))
        fun put(circuit: Block, t: BlockType, x: Double, y: Double) { p = Plans.place(p, lvl, circuit.id, t, x, y).first }
        // kitchen (0..4 × 0..3.5)
        put(keuken, BlockType.STOPCONTACT, 0.4, 1.2); put(keuken, BlockType.STOPCONTACT, 1.6, 0.3); put(keuken, BlockType.STOPCONTACT, 3.0, 0.3)
        put(keuken, BlockType.STOPCONTACT, 3.2, 3.3)
        // living (4..10 × 0..4.5)
        put(living, BlockType.STOPCONTACT, 4.4, 1.0); put(living, BlockType.STOPCONTACT, 7.0, 0.3); put(living, BlockType.STOPCONTACT, 9.6, 1.5)
        put(living, BlockType.STOPCONTACT, 9.6, 3.8); put(living, BlockType.STOPCONTACT, 6.0, 4.2)
        // slaapkamer (0..4 × 3.5..7)
        put(living, BlockType.STOPCONTACT, 0.4, 6.4); put(living, BlockType.STOPCONTACT, 3.6, 6.7)
        // lights: kitchen and living with a switch each, hall with two two-way switches
        put(licht, BlockType.SCHAKELAAR, 3.7, 3.2); put(licht, BlockType.LICHTPUNT, 2.0, 1.75)
        put(licht, BlockType.SCHAKELAAR, 4.6, 4.3); put(licht, BlockType.LICHTPUNT, 6.0, 2.25); put(licht, BlockType.LICHTPUNT, 8.5, 2.25)
        put(licht, BlockType.WISSELSCHAKELAAR, 10.2, 4.3); put(licht, BlockType.LICHTPUNT, 11.0, 1.2); put(licht, BlockType.LICHTPUNT, 11.0, 3.2)
        put(licht, BlockType.WISSELSCHAKELAAR, 11.7, 0.3)
        put(licht, BlockType.SCHAKELAAR, 3.7, 5.0); put(licht, BlockType.LICHTPUNT, 2.0, 5.25)
        // the board hangs in the hall
        put(licht, BlockType.VERDEELBORD, 11.9, 3.4)
        // bathroom (12..15 × 0..2.5)
        put(bad, BlockType.STOPCONTACT, 12.4, 2.2); put(bad, BlockType.LICHTPUNT, 13.5, 1.25)
        p = p.copy(plan = p.plan.copy(levels = p.plan.levels.map { l ->
            // the oven and the washing machine stand in their rooms too
            l.copy(items = l.items + listOfNotNull(
                p.root.walk().firstOrNull { it.type == BlockType.OVEN }?.let { PlanItem(blockId = it.id, x = 2.2, y = 3.1) },
                p.root.walk().firstOrNull { it.type == BlockType.WASMACHINE }?.let { PlanItem(blockId = it.id, x = 14.5, y = 0.6) },
            ))
        }))
        // a double socket next to the TV and one above the kitchen worktop (each one point)
        fun double(x: Double, y: Double) {
            val i = p.plan.levels.single().items.minBy { (it.x - x) * (it.x - x) + (it.y - y) * (it.y - y) }
            p = Plans.setOutlets(p, lvl, i.id, 2)
        }
        double(7.0, 0.0); double(1.6, 0.0)
        // furniture, drawn dashed
        fun obj(preset: ObjectPreset, cx: Double, cy: Double) { p = Plans.addObject(p, lvl, preset, cx, cy).first }
        obj(ObjectPreset.KITCHEN, 2.0, 0.3); obj(ObjectPreset.TABLE, 2.0, 2.0)
        obj(ObjectPreset.SOFA, 7.0, 3.9); obj(ObjectPreset.TV, 7.0, 0.25); obj(ObjectPreset.ROUND_TABLE, 5.2, 2.0)
        obj(ObjectPreset.BED, 2.0, 5.95); obj(ObjectPreset.WARDROBE, 3.2, 3.85)
        obj(ObjectPreset.BATH, 12.85, 0.4); obj(ObjectPreset.SINK, 14.5, 2.2)
        // the connection and the earthing: meter and disconnector by the board, the electrode outside the front wall
        obj(ObjectPreset.METER, 12.8, 3.1); obj(ObjectPreset.EARTH_SWITCH, 12.8, 4.1); obj(ObjectPreset.EARTH, 12.8, 5.2)
        // the cables of every circuit, and their lengths taken from the plan
        for (k in p.root.circuits()) {
            p = CableRoutes.auto(p, lvl, k.id)
            CableRoutes.measure(p, k.id)?.let { m -> p = p.mapRoots { r -> r.update(k.id) { it.copy(cableLengthM = m.farthestM) } } }
        }
        return p
    }

    fun apartmentBuilding(): Project {
        val zolder = Block.create(BlockType.VERDEELBORD).copy(
            label = "APP_ZOLDER",
            children = listOf(
                Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 300mA", ampere = 40, sensitivityMa = 300, rcdType = "A", poles = 2,
                    children = listOf(
                        k(20, 2, "XVB", 2.5, 3, 18.0, "Keuken", sc(4, "Keuken")),
                        k(20, 2, "XVB", 2.5, 3, 22.0, "Living", sc(6, "Living"), sc(2, "Slaapkamer")),
                        k(16, 2, "XVB", 1.5, 3, 25.0, "Verlichting", tl(lp(3, "Living")), tl(lp(2, "Keuken")), tl(lp(1, "Hal"))),
                        k(16, 3, "XVB", 2.5, 5, 12.0, "", dev(BlockType.KOOKFORNUIS, "Keuken").copy(poles = 4)),
                        k(20, 2, "XVB", 2.5, 3, 12.0, "", dev(BlockType.OVEN, "Keuken")),
                        k(10, 2, "XVB", 1.5, 3, 5.0, "Beltransfo", dev(BlockType.TRANSFORMATOR)),
                        Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 30mA", ampere = 40, sensitivityMa = 30, rcdType = "A",
                            children = listOf(
                                k(20, 2, "XVB", 2.5, 3, 10.0, "Badkamer", sc(2, "Badkamer"), lp(2, "Badkamer")),
                                k(20, 2, "EXVB", 2.5, 3, 15.0, "", dev(BlockType.WASMACHINE, "Badkamer")),
                                k(20, 2, "XVB", 2.5, 3, 15.0, "", dev(BlockType.VAATWASSER, "Keuken")),
                            )),
                    )),
            ),
        )
        fun app(name: String) = Block.create(BlockType.VERDEELBORD).copy(label = name, children = listOf(
            Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 300mA", sensitivityMa = 300, ampere = 40,
                children = listOf(k(20, 2, "XVB", 2.5, 3, 15.0, "", sc(6)), k(16, 2, "XVB", 1.5, 3, 15.0, "", sw(lp(4))))),
        ))
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Hoofddifferentieel", ampere = 40, sensitivityMa = 300, rcdType = "A", poles = 4,
            children = listOf(
                k(25, 3, "EXVB", 6.0, 5, 20.0, "GARAGE_SCHAKELBORD_1", app("GARAGE_SCHAKELBORD_1")),
                k(25, 3, "XVB", 10.0, 5, 25.0, "APP_ZOLDER", zolder),
                k(25, 3, "XVB", 10.0, 5, 15.0, "APP_DUPLEX", app("APP_DUPLEX")),
                k(25, 3, "XVB", 10.0, 5, 8.0, "APP_GELIJKVLOERS", app("APP_GELIJKVLOERS")),
                k(25, 3, "XVB", 10.0, 5, 12.0, "APP_VERDIEPING_1", app("APP_VERDIEPING_1")),
                k(16, 3, "XVB", 2.5, 5, 10.0, "Gemeenschappelijk", sc(1), sc(1), sc(1)),
                Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 30mA", ampere = 40, sensitivityMa = 30, rcdType = "A", poles = 4,
                    children = listOf(k(16, 2, "XVB", 1.5, 3, 30.0, "Trappenhal", sw(lp(1, "Trappenhal"))))),
            ),
        )
        val root = Block.create(BlockType.AANSLUITING).copy(
            label = "TELLER", ampere = 32, poles = 4, cableType = "XVB", cableSection = 10.0, cableCores = 4,
            children = listOf(Block.create(BlockType.HOOFDSCHAKELAAR).copy(label = "Alg. schakelaar", ampere = 32, poles = 4, children = listOf(main))),
        )
        return Project(
            name = "ALGEMEEN BORD", address = "Voorbeeldstraat 1, 9000 Gent", installer = "Voorbeeld Elektro BV",
            installerAddress = "Ambachtsweg 3, 9000 Gent", installerVat = "BE 0000.000.000",
            installerPhone = "+32 9 000 00 00", installerEmail = "info@voorbeeld.be",
            client = "Voorbeeld Klant", clientAddress = "Klantlaan 10, 8500 Kortrijk", boardNumber = "VB_001_ALGEMEEN",
            drawnBy = "SE", root = root,
        )
    }

    fun house(): Project {
        val spec = TextParser.parse(
            """
            Ввод 40A.
            Кухня: 8 розеток, варочная панель, духовка, посудомойка, холодильник, микроволновка, 3 светильника
            Ванная: 2 розетки, 2 светильника, выключатель
            Гостиная: 7 розеток, 4 светильника, 2 выключателя
            Спальня 1: 4 розетки, светильник
            Спальня 2: 4 розетки, светильник
            Гараж: стиральная машина, сушилка, морозильник, 2 розетки, 2 светильника
            """.trimIndent()
        ).spec
        return Project(name = "Eengezinswoning", address = "Voorbeeldlaan 5, 9000 Gent", root = SchemaGenerator.generate(spec))
    }

    fun withErrors(): Project {
        val root = Block.create(BlockType.AANSLUITING).copy(
            ampere = 40,
            children = listOf(
                Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel", sensitivityMa = 300, ampere = 40, children = listOf(
                    k(20, 2, "XVB", 2.5, 3, 20.0, "", sc(6, "Living"), sc(4, "Living")),
                    k(20, 2, "XVB", 1.5, 3, 15.0, "", lp(6, "Living")),
                    k(20, 2, "XVB", 2.5, 3, 10.0, "", dev(BlockType.WASMACHINE, "Berging")),
                    k(16, 2, "XVB", 1.5, 3, 25.0, "", sc(2, "Badkamer")),
                    k(16, 2, "XVB", 2.5, 3, 95.0, "Tuinhuis", sc(2, "Tuinhuis"), dev(BlockType.VERWARMING, "Tuinhuis")),
                )),
            ),
        )
        return Project(name = "Controle (met fouten)", root = root)
    }
}
