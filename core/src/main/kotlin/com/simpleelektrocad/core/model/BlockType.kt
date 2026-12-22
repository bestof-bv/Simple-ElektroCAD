package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable

/** Broad role of a block in an eendraadschema (single-line diagram). */
enum class Category {
    /** Grid connection / meter. */
    SUPPLY,
    /** Main switch and residual current devices (differentieelschakelaars). */
    PROTECTION,
    /** A circuit (kring) — represented by its circuit breaker (automaat). */
    CIRCUIT,
    /** Switches that control downstream consumers. */
    CONTROL,
    /** End consumers: sockets, lights, appliances. */
    CONSUMER,
}

/**
 * The palette of "simple blocks" the user assembles the schema from.
 *
 * @param nl Dutch (Belgian AREI) name, used on the drawing.
 * @param ru Russian name, used in the UI.
 * @param short Abbreviation drawn inside appliance symbols.
 * @param defaultPowerW Typical power used for load estimation.
 */
@Serializable
enum class BlockType(
    val nl: String,
    val ru: String,
    val category: Category,
    val short: String,
    val defaultPowerW: Int = 0,
) {
    AANSLUITING("Aansluiting", "Ввод / счётчик", Category.SUPPLY, "kWh"),
    HOOFDSCHAKELAAR("Hoofdschakelaar", "Главный выключатель", Category.PROTECTION, "HS"),
    DIFFERENTIEEL("Differentieelschakelaar", "УЗО (дифференциал)", Category.PROTECTION, "Δ"),
    AUTOMAAT("Automaat (kring)", "Автомат (линия)", Category.CIRCUIT, "A"),
    VERDEELBORD("Onderverdeelbord", "Подщит (verdeelbord)", Category.SUPPLY, "VB"),
    SCHAKELAAR("Schakelaar", "Выключатель", Category.CONTROL, "S"),
    WISSELSCHAKELAAR("Wisselschakelaar", "Проходной выключатель", Category.CONTROL, "WS"),
    KRUISSCHAKELAAR("Kruisschakelaar", "Перекрёстный выключатель", Category.CONTROL, "KS"),
    TELERUPTOR("Teleruptor", "Импульсное реле", Category.CONTROL, "TL"),
    DIMMER("Dimmer", "Диммер", Category.CONTROL, "DIM"),
    DRUKKNOP("Drukknop", "Кнопка", Category.CONTROL, "DR"),
    BEWEGINGSMELDER("Bewegingsmelder", "Датчик движения", Category.CONTROL, "BM"),
    THERMOSTAAT("Thermostaat", "Термостат", Category.CONTROL, "TH"),
    /** Staircase timer (minuterie) on the DIN rail. */
    TIJDSCHAKELAAR("Tijdschakelaar (minuterie)", "Таймер освещения (минутерия)", Category.CONTROL, "TS"),
    /** Time switch with a programme (e.g. the boiler on night tariff), on the DIN rail. */
    SCHAKELKLOK("Schakelklok", "Таймер по расписанию", Category.CONTROL, "SK"),
    /** Devices on the DC side of an inverter. */
    DC_SCHEIDER("DC-lastscheider", "Выключатель постоянного тока (DC)", Category.CONTROL, "DC"),
    DC_ZEKERING("DC-smeltzekering", "Предохранитель DC", Category.CONTROL, "gPV"),
    DC_OVERSPANNING("Overspanningsbeveiliging DC", "Защита от перенапряжения DC (УЗИП)", Category.CONTROL, "SPD"),
    /** Any other modular device on the rail (contactor, timer, surge arrester, …); its width is set by the user. */
    MODULAIR("Modulair toestel", "Компонент щита", Category.CONTROL, "MT"),
    STOPCONTACT("Stopcontact", "Розетка", Category.CONSUMER, "SC", 300),
    LICHTPUNT("Lichtpunt", "Светильник", Category.CONSUMER, "L", 60),
    WANDLICHTPUNT("Wandlichtpunt", "Настенный светильник", Category.CONSUMER, "WL", 60),
    TL_ARMATUUR("Fluorescentie- / ledarmatuur", "Линейный светильник (люминесцентный / LED)", Category.CONSUMER, "FL", 40),
    PROJECTOR("Projector", "Прожектор", Category.CONSUMER, "PR", 50),
    NOODVERLICHTING("Autonome noodverlichting", "Аварийный светильник", Category.CONSUMER, "NV", 5),
    BEL("Bel", "Звонок", Category.CONSUMER, "BL", 10),
    KOOKFORNUIS("Kookfornuis", "Варочная панель", Category.CONSUMER, "KF", 7000),
    OVEN("Oven", "Духовка", Category.CONSUMER, "OV", 3000),
    WASMACHINE("Wasmachine", "Стиральная машина", Category.CONSUMER, "WM", 2200),
    DROOGKAST("Droogkast", "Сушильная машина", Category.CONSUMER, "DK", 2500),
    VAATWASSER("Vaatwasser", "Посудомоечная машина", Category.CONSUMER, "VW", 2000),
    BOILER("Elektrische boiler", "Бойлер", Category.CONSUMER, "BO", 2400),
    VERWARMING("Elektrische verwarming", "Электрообогрев", Category.CONSUMER, "VR", 2000),
    ACCUVERWARMING("Accumulatieverwarming", "Аккумуляционный обогреватель", Category.CONSUMER, "AV", 3000),
    WARMTEPOMP("Warmtepomp", "Тепловой насос", Category.CONSUMER, "WP", 3500),
    LAADPAAL("Laadpaal", "Зарядка электромобиля", Category.CONSUMER, "LP", 7400),
    VENTILATIE("Ventilatie / dampkap", "Вентиляция / вытяжка", Category.CONSUMER, "VE", 200),
    TRANSFORMATOR("Beltransformator", "Трансформатор (звонок/управление)", Category.CONSUMER, "T", 50),
    KOELKAST("Koelkast", "Холодильник", Category.CONSUMER, "KK", 150),
    DIEPVRIES("Diepvriezer", "Морозильник", Category.CONSUMER, "DV", 200),
    MICROGOLF("Microgolfoven", "Микроволновка", Category.CONSUMER, "MG", 1200),
    KOFFIEMACHINE("Koffiemachine", "Кофемашина", Category.CONSUMER, "KM", 1500),
    SAUNA("Sauna", "Сауна", Category.CONSUMER, "SA", 6000),
    POMP("Pomp", "Насос", Category.CONSUMER, "PO", 750),
    /** Inverter: the AC circuit on one side, PV strings and a battery (its children) on the DC side. */
    OMVORMER("Omvormer", "Инвертор", Category.CONSUMER, "OMV", 5000),
    ZONNEPANELEN("Zonnepanelen", "Солнечные панели", Category.CONSUMER, "PV", 0),
    THUISBATTERIJ("Thuisbatterij", "Домашняя батарея", Category.CONSUMER, "BAT", 0),
    DIVERS("Ander toestel", "Другой потребитель", Category.CONSUMER, "?", 1000),
    ;

    val isConsumer: Boolean get() = category == Category.CONSUMER

    /** Two-way and intermediate switches: several switching points for the same lights. */
    val isMultiWay: Boolean get() = this == WISSELSCHAKELAAR || this == KRUISSCHAKELAAR

    /** Switches of any kind (they control the lights hanging below them). */
    val isSwitch: Boolean get() = this == SCHAKELAAR || isMultiWay || this == DIMMER || this == DRUKKNOP || this == BEWEGINGSMELDER

    /** Can be a control unit of a home automation system (AREI tabel 2.23, J): a switch or a switched socket. */
    val canBeSmart: Boolean get() = isSwitch || this == STOPCONTACT || this == THERMOSTAAT

    /** Light points of any kind (AREI tabel 2.23: lichtpunt, wandlichtpunt, fluorescentie, projector, noodverlichting). */
    val isLight: Boolean get() = this in lights

    /** Devices on the DIN rail of the board that switch the loads hanging below them. */
    val isRailControl: Boolean get() = this == TELERUPTOR || this == TIJDSCHAKELAAR || this == SCHAKELKLOK

    /**
     * Appliances that by good practice / AREI get their own circuit: a freezer so that no other fault thaws it,
     * a PV inverter because nothing else may be connected to its circuit.
     */
    val needsDedicatedCircuit: Boolean
        get() = this in setOf(KOOKFORNUIS, OVEN, WASMACHINE, DROOGKAST, VAATWASSER, BOILER, VERWARMING, ACCUVERWARMING, WARMTEPOMP, LAADPAAL, DIEPVRIES, SAUNA, OMVORMER, ZONNEPANELEN, THUISBATTERIJ, POMP)

    /** Sources: they feed the installation instead of taking power from it. */
    val isSource: Boolean get() = this == OMVORMER || isDcSource

    /** Sources on the DC side: only behind an inverter. */
    val isDcSource: Boolean get() = this == ZONNEPANELEN || this == THUISBATTERIJ

    /** Devices between the inverter and a DC source. */
    val isDcDevice: Boolean get() = this == DC_SCHEIDER || this == DC_ZEKERING || this == DC_OVERSPANNING

    /** Appliances that must be behind a 30 mA RCD (AREI art. 86 / wet appliances). */
    val needs30mA: Boolean
        get() = this in setOf(WASMACHINE, DROOGKAST, VAATWASSER, LAADPAAL)

    companion object {
        val consumers: List<BlockType> = entries.filter { it.isConsumer }

        private val lights = setOf(LICHTPUNT, WANDLICHTPUNT, TL_ARMATUUR, PROJECTOR, NOODVERLICHTING)

        /** What a light switch may switch: the lights, a fan or a switched socket. */
        private val switched = listOf(LICHTPUNT, WANDLICHTPUNT, TL_ARMATUUR, PROJECTOR, VENTILATIE, STOPCONTACT)

        /** Which block types may be placed directly below a given parent type. */
        fun allowedChildren(parent: BlockType): List<BlockType> = when (parent) {
            AANSLUITING, VERDEELBORD -> listOf(HOOFDSCHAKELAAR, DIFFERENTIEEL, AUTOMAAT)
            HOOFDSCHAKELAAR -> listOf(DIFFERENTIEEL, AUTOMAAT)
            DIFFERENTIEEL -> listOf(DIFFERENTIEEL, AUTOMAAT)
            AUTOMAAT -> listOf(SCHAKELAAR, WISSELSCHAKELAAR, DIMMER, DRUKKNOP, BEWEGINGSMELDER, TELERUPTOR, TIJDSCHAKELAAR,
                SCHAKELKLOK, THERMOSTAAT, MODULAIR, VERDEELBORD) + consumers.filter { !it.isDcSource }
            MODULAIR -> consumers.filter { !it.isDcSource }
            SCHAKELKLOK -> consumers.filter { !it.isSource }
            OMVORMER, DC_SCHEIDER, DC_ZEKERING, DC_OVERSPANNING -> listOf(DC_SCHEIDER, DC_ZEKERING, DC_OVERSPANNING, ZONNEPANELEN, THUISBATTERIJ)
            SCHAKELAAR, TELERUPTOR, DIMMER, DRUKKNOP, BEWEGINGSMELDER, TIJDSCHAKELAAR -> switched
            THERMOSTAAT -> listOf(VERWARMING, ACCUVERWARMING, WARMTEPOMP, BOILER)
            // a two-way switch continues to the next switching point (intermediate or the second two-way switch)
            WISSELSCHAKELAAR -> listOf(KRUISSCHAKELAAR, WISSELSCHAKELAAR) + switched
            KRUISSCHAKELAAR -> listOf(KRUISSCHAKELAAR, WISSELSCHAKELAAR)
            else -> emptyList()
        }
    }
}
