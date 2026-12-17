package com.simpleelektrocad.core.model

import com.simpleelektrocad.core.ai.SchemaGenerator
import com.simpleelektrocad.core.ai.TextParser

/** Built-in example projects (fictitious data). */
object Examples {

    data class Example(val title: String, val description: String, val build: () -> Project)

    val all: List<Example> by lazy {
        listOf(
            Example("Квартирный дом: общий щит + щит квартиры", "ALGEMEEN BORD 3x230V с фидерами на щиты квартир, подщит APP_ZOLDER") { apartmentBuilding() },
            Example("Частный дом (сгенерирован ИИ)", "Кухня, ванная, гостиная, спальни, гараж с зарядкой") { house() },
            Example("Ошибки для проверки", "Схема с типичными ошибками: 10 розеток, тонкий кабель, нет 30 mA, длинная линия") { withErrors() },
        )
    }

    private fun k(a: Int, poles: Int, cable: String, sec: Double, cores: Int, len: Double? = null, label: String = "", vararg c: Block) =
        Block.create(BlockType.AUTOMAAT).copy(ampere = a, poles = poles, cableType = cable, cableSection = sec, cableCores = cores,
            cableLengthM = len, label = label, children = c.toList())

    private fun sc(n: Int = 1, room: String = "") = Block.create(BlockType.STOPCONTACT).copy(count = n, room = room)
    private fun lp(n: Int = 1, room: String = "") = Block.create(BlockType.LICHTPUNT).copy(count = n, room = room)
    private fun sw(vararg c: Block) = Block.create(BlockType.SCHAKELAAR).copy(children = c.toList())
    private fun tl(vararg c: Block) = Block.create(BlockType.TELERUPTOR).copy(children = c.toList())
    private fun dev(t: BlockType, room: String = "") = Block.create(t).copy(room = room)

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
            client = "Voorbeeld Klant", clientAddress = "Klantlaan 10, 8500 Kortrijk", boardNumber = "VB_001_ALGEMEEN",
            drawnBy = "SE", root = root,
        )
    }

    fun house(): Project {
        val spec = TextParser.parse(
            """
            Ввод 40A.
            Кухня: 8 розеток, варочная панель, духовка, посудомойка, 3 светильника
            Ванная: 2 розетки, 2 светильника, выключатель
            Гостиная: 7 розеток, 4 светильника, 2 выключателя
            Спальня 1: 4 розетки, светильник
            Спальня 2: 4 розетки, светильник
            Гараж: стиральная машина, сушилка, 2 розетки, 2 светильника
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
