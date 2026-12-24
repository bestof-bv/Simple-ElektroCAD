package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.SchemaGenerator
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.calc.BoardSize
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.CheckProfile
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.model.Plans
import com.simpleelektrocad.core.model.PlanOpening
import com.simpleelektrocad.core.model.OpeningKind
import com.simpleelektrocad.core.model.WallSide
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.remove
import com.simpleelektrocad.core.model.update
import com.simpleelektrocad.core.model.parentOf
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.render.DxfExporter
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.report.Bom
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun rcd(ma: Int, vararg c: Block) = Block.create(BlockType.DIFFERENTIEEL).copy(sensitivityMa = ma, ampere = 40, children = c.toList())
private fun circuit(a: Int, s: Double, vararg c: Block) = Block.create(BlockType.AUTOMAAT).copy(ampere = a, cableSection = s, children = c.toList())
private fun item(t: BlockType, n: Int = 1, room: String = "") = Block.create(t).copy(count = n, room = room)
private fun supply(vararg c: Block) = Block.create(BlockType.AANSLUITING).copy(ampere = 40, children = c.toList())

class BomTest {
    @Test
    fun countsDevicesAndCableMetres() {
        val root = supply(
            rcd(
                300,
                circuit(20, 2.5, item(BlockType.STOPCONTACT, 3)).copy(cableLengthM = 12.0),
                circuit(20, 2.5, item(BlockType.STOPCONTACT, 2)).copy(cableLengthM = 8.5),
                circuit(16, 1.5, Block.create(BlockType.SCHAKELAAR).copy(children = listOf(item(BlockType.LICHTPUNT, 2)))),
            ),
        )
        val lines = Bom.of(Project(root = root))
        fun qty(d: String) = lines.first { it.description.startsWith(d) }.qty
        assertEquals(5.0, qty("Stopcontact"))
        assertEquals(2.0, qty("Lichtpunt"))
        assertEquals(1.0, qty("Schakelaar"))
        assertEquals(2.0, qty("Automaat 2P C20 A"))
        assertEquals(20.5, qty("Kabel XVB Cca 3G2,5"))
        assertTrue(lines.first { it.description.startsWith("Kabel XVB Cca 3G1,5") }.description.contains("zonder lengte"))
        assertEquals(1, lines.count { it.group == Bom.Group.KASTEN && it.description.startsWith("Verdeelkast") })
        val csv = Bom.toCsv(lines)
        assertTrue(csv.startsWith("\uFEFFGroep;Omschrijving;Aantal;Eenheid"))
        assertTrue(csv.contains("20,5;m"))
    }

    @Test
    fun boardModulesAndSize() {
        val root = supply(
            Block.create(BlockType.HOOFDSCHAKELAAR).copy(poles = 2, children = listOf(
                rcd(300, circuit(16, 2.5, item(BlockType.STOPCONTACT)), circuit(20, 2.5, item(BlockType.STOPCONTACT)).copy(poles = 4)),
                rcd(30, circuit(16, 2.5, item(BlockType.WASMACHINE))),
            )),
        )
        val r = BoardSize.of(root, "TEST", 20)
        // main switch 2 + RCDs 2 + 2 + breakers 2P 2 + 4P 4 + 2P 2
        assertEquals(14, r.modules)
        assertEquals(17, r.withReserve)
        assertEquals(mapOf(13 to 2, 18 to 1), r.rows)
        // one module per pole
        assertEquals(listOf(1, 2, 3, 4), (1..4).map { BoardSize.modules(Block.create(BlockType.AUTOMAAT).copy(poles = it)) })
        // a sub-board's devices are not counted in the board that feeds it (only the feeder breaker)
        val withSub = Boards.addSubBoard(root, root.id, "GARAGE", poles = 2, ampere = 25)
        assertEquals(16, BoardSize.of(withSub, "TEST", 20).modules)
    }
}

class ProfileTest {
    private val sevenSockets = supply(rcd(300, circuit(20, 2.5, item(BlockType.STOPCONTACT, 7))))

    @Test
    fun strictProfileTightensLimits() {
        val arei = RuleEngine.check(Project(root = sevenSockets))
        assertTrue(arei.none { it.ruleId == "MAX_8_SOCKETS" })
        val strict = Project(root = sevenSockets, checks = CheckProfile.STRICT)
        val f = RuleEngine.check(strict).first { it.ruleId == "MAX_8_SOCKETS" }
        assertTrue(f.message.contains("Strikt"))
        // the fix splits at the profile's limit
        val fixed = RuleEngine.autoFix(strict, strict.root)
        assertTrue(fixed.circuits().all { k -> k.children.sumOf { it.count } <= 6 })
    }

    @Test
    fun profileJsonCannotRelaxArei() {
        val p = CheckProfile.fromJson("""{"name":"los","dropLimitOtherPct":9.0,"maxSocketsPerCircuit":12,"minSocketSection":1.5}""")
        assertEquals(5.0, p.dropLimitOtherPct)
        assertEquals(8, p.maxSocketsPerCircuit)
        assertEquals(2.5, p.minSocketSection)
        assertEquals(CheckProfile.STRICT, CheckProfile.fromJson(CheckProfile.toJson(CheckProfile.STRICT)))
    }

    @Test
    fun dropLimitFollowsProfile() {
        val root = supply(rcd(300, circuit(20, 2.5, item(BlockType.STOPCONTACT, 4).copy(powerW = 1000)).copy(cableLengthM = 25.0)))
        val calc = Calculations.analyze(Project(root = root, checks = CheckProfile.STRICT)).single()
        assertEquals(4.0, calc.dropLimitPct)
    }
}

class EarthingTest {
    private val root = supply(rcd(300, circuit(20, 2.5, item(BlockType.STOPCONTACT, 4)), circuit(16, 1.5, item(BlockType.LICHTPUNT, 3))))

    @Test
    fun missingResistanceIsReported() {
        assertTrue(RuleEngine.check(Project(root = root)).any { it.ruleId == "EARTH" && it.severity == Severity.INFO })
        assertTrue(RuleEngine.check(Project(root = root, earthing = "TN-S")).none { it.ruleId == "EARTH" })
    }

    @Test
    fun between30And100OhmNeeds30mAEverywhere() {
        val p = Project(root = root, earthResistanceOhm = 60.0)
        val f = RuleEngine.check(p).first { it.ruleId == "EARTH_30MA" }
        assertEquals(Severity.ERROR, f.severity)
        val fixed = f.fix!!.apply(p.root)
        assertTrue(RuleEngine.check(p.copy(root = fixed)).none { it.ruleId == "EARTH_30MA" })
        assertTrue(RuleEngine.check(p.copy(earthResistanceOhm = 25.0)).none { it.ruleId.startsWith("EARTH") })
    }

    @Test
    fun tooHighResistanceAndTouchVoltage() {
        val p = Project(root = root, earthResistanceOhm = 180.0)
        val f = RuleEngine.check(p)
        assertTrue(f.any { it.ruleId == "EARTH" && it.severity == Severity.ERROR })
        val touch = f.first { it.ruleId == "TOUCH_VOLTAGE" }
        // 180 Ω × 0.3 A = 54 V; a 100 mA RCD gives 18 V
        assertTrue(touch.message.contains("54"))
        assertEquals(100, touch.fix!!.apply(p.root).walk().first { it.type == BlockType.DIFFERENTIEEL }.sensitivityMa)
    }
}

class ShortCircuitTest {
    @Test
    fun breakingCapacityAgainstIkMax() {
        val k = circuit(16, 2.5, item(BlockType.STOPCONTACT, 2)).copy(breakingCapacityKa = 3.0)
        val p = Project(root = supply(rcd(300, k)), ikMaxKa = 6.0)
        val f = RuleEngine.check(p).first { it.ruleId == "BREAKING_CAPACITY" }
        assertEquals(Severity.ERROR, f.severity)
        assertEquals(6.0, f.fix!!.apply(p.root).find(k.id)!!.breakingCapacityKa)
        // unknown Icn above 3 kA: a warning; at the assumed 3 kA nothing but the note
        val unknown = p.copy(root = supply(rcd(300, k.copy(breakingCapacityKa = null))))
        assertEquals(Severity.WARNING, RuleEngine.check(unknown).first { it.ruleId == "BREAKING_CAPACITY" }.severity)
        val assumed = unknown.copy(ikMaxKa = null)
        assertTrue(RuleEngine.check(assumed).none { it.ruleId == "BREAKING_CAPACITY" })
        assertTrue(RuleEngine.check(assumed).any { it.ruleId == "IK_MAX" })
    }

    @Test
    fun feederCableLowersIkMaxInSubBoard() {
        var root = supply(rcd(300, circuit(16, 2.5, item(BlockType.STOPCONTACT))))
        root = Boards.addSubBoard(root, root.id, "GARAGE", poles = 2, ampere = 25)
        val feeder = root.circuits().first { k -> k.children.any { it.type == BlockType.VERDEELBORD } }
        root = root.update(feeder.id) { it.copy(cableLengthM = 30.0) }
        // give the sub-board a circuit
        val subRcd = root.walk().last { it.type == BlockType.DIFFERENTIEEL }
        root = root.update(subRcd.id) { it.copy(children = listOf(circuit(16, 2.5, item(BlockType.STOPCONTACT)))) }
        val calcs = Calculations.analyze(Project(root = root, ikMaxKa = 6.0))
        assertEquals(6000.0, calcs.first { it.circuitId == feeder.id }.ikMaxA!!, 1.0)
        val sub = calcs.first { c -> root.walk().first { it.id == c.circuitId }.children.any { it.type == BlockType.STOPCONTACT } && c.circuitId != root.circuits().first().id }
        // 6 kA source: Zq = 230/6000 = 0.038 Ω; feeder loop 2 × 0.0225 × 30 / 6 = 0.225 Ω → ≈ 876 A
        assertEquals(230.0 / (230.0 / 6000.0 + 2 * 0.0225 * 30 / 6.0), sub.ikMaxA!!, 1.0)
    }
}

class DeratingTest {
    @Test
    fun groupedCablesNeedALargerSection() {
        val k = circuit(20, 2.5, item(BlockType.STOPCONTACT, 4)).copy(installMethod = "BUIS", bundled = 6)
        val iz = Standards.izCorrected(k)!!
        assertEquals(24.0 * 0.57, iz, 0.01)
        val p = Project(root = supply(rcd(300, k)))
        val f = RuleEngine.check(p).first { it.ruleId == "CABLE_DERATED" }
        val s = f.fix!!.apply(p.root).find(k.id)!!.cableSection!!
        assertTrue(Standards.izCorrected(k.copy(cableSection = s))!! >= 20.0)
        // without laying conditions no derating is applied
        assertNull(Standards.izCorrected(k.copy(installMethod = null, bundled = null)))
    }
}

class DxfTest {
    @Test
    fun writesAllSheetsAsDxf() {
        val p = Examples.all.first().build()
        val sheets = EplanLayout().layout(p)
        val dxf = DxfExporter.toDxf(sheets)
        assertTrue(dxf.startsWith("0\r\nSECTION\r\n2\r\nHEADER"))
        assertTrue(dxf.contains("ENTITIES"))
        assertTrue(dxf.trimEnd().endsWith("EOF"))
        assertTrue(dxf.contains("OEC_ACCENT"))
        assertEquals("\\U+0394U 2\\U+00B2", DxfExporter.escape("ΔU 2²"))
        // every byte is ASCII
        assertTrue(dxf.all { it.code < 128 })
        java.io.File("build/dxf").mkdirs()
        java.io.File("build/dxf/example0.dxf").writeText(dxf)
    }
}

class PlanTest {
    private fun base(): Pair<Project, String> {
        val k = circuit(16, 1.5)
        val sockets = circuit(20, 2.5)
        var p = Project(root = supply(rcd(300, k, sockets)))
        p = Plans.addLevel(p, "Gelijkvloers")
        return p to k.id
    }

    @Test
    fun roomsArePackedInRows() {
        var (p, _) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Keuken", 4.0, 3.5).first
        p = Plans.addRoom(p, lvl, "Living", 6.0, 4.5).first
        p = Plans.addRoom(p, lvl, "Garage", 12.0, 6.0).first
        val rooms = p.plan.levels.single().rooms
        assertEquals(listOf(0.0, 4.0, 0.0), rooms.map { it.x })
        assertEquals(listOf(0.0, 0.0, 4.5), rooms.map { it.y })
    }

    @Test
    fun everyTapIsANewPointAgainstTheWall() {
        var (p, _) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Keuken", 4.0, 3.5).first
        val socketCircuit = p.root.circuits()[1].id
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 1.0, 1.0).first
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 3.0, 0.8).first
        // each tap adds a point of its own
        val placed = p.plan.levels.single().items.map { it.blockId }
        assertEquals(2, placed.distinct().size)
        assertTrue(placed.all { id -> p.root.find(id)!!.count == 1 && p.root.find(id)!!.room == "Keuken" })
        // both stuck to the nearest (top) wall
        assertTrue(p.plan.levels.single().items.all { it.y < 0.1 }, p.plan.levels.single().items.toString())
        // a free one stays where it was put
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 2.0, 2.0, free = true).first
        val freeItem = p.plan.levels.single().items.last()
        assertTrue(freeItem.free); assertEquals(2.0, freeItem.x, 1e-9); assertEquals(2.0, freeItem.y, 1e-9)
        // back on the wall when free is switched off
        p = Plans.setFree(p, lvl, freeItem.id, false)
        val i = p.plan.levels.single().items.last()
        assertTrue(i.x < 0.1 || i.y < 0.1 || i.x > 3.9 || i.y > 3.4, i.toString())
        // removing the item removes its block
        val items = p.plan.levels.single().items
        p = Plans.removeItem(p, lvl, items[0].id)
        assertNull(p.root.find(items[0].blockId))
    }

    @Test
    fun multipleSocketIsOnePoint() {
        var (p, _) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Living", 5.0, 4.0).first
        val socketCircuit = p.root.circuits()[1].id
        // the circuit has a block of 2 sockets from the schema: place them from the schema
        p = p.mapRoots { it.update(socketCircuit) { c -> c.copy(children = listOf(item(BlockType.STOPCONTACT, 2, "Living"))) } }
        val existing = Plans.unplaced(p, socketCircuit).single { it.type == BlockType.STOPCONTACT }
        p = Plans.placeExisting(p, lvl, existing.id, 1.0, 0.5).first
        p = Plans.placeExisting(p, lvl, existing.id, 4.0, 0.5).first
        assertNull(Plans.placeExisting(p, lvl, existing.id, 2.0, 0.5).second)
        assertTrue(Plans.unplaced(p, socketCircuit).none { it.id == existing.id })
        // a double socket in the second point splits it off into a block of its own
        val second = p.plan.levels.single().items[1]
        p = Plans.setOutlets(p, lvl, second.id, 2)
        val moved = p.plan.levels.single().items[1]
        val own = p.root.find(moved.blockId)!!
        assertEquals(2, own.outlets); assertEquals(1, own.count)
        assertEquals(1, p.root.find(existing.id)!!.count)
        assertTrue(Bom.of(p).any { it.description.contains("dubbel") })
        val sheet = PlanLayout().sheet(p, p.plan.levels.single(), null).first
        assertTrue(sheet.shapes.any { it is com.simpleelektrocad.core.render.Shape.Text && it.text.startsWith("2× / 3×") })
    }

    @Test
    fun devicesMoveBetweenCircuitsAndMacrosAddACircuit() {
        var (p, light) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Living", 5.0, 4.0).first
        val sockets = p.root.circuits()[1].id
        val rcd = p.root.children.single { it.type == BlockType.DIFFERENTIEEL }.id
        // on the RCD: a new socket circuit is made with the socket in it
        val (p1, item, k) = Plans.placeOn(p, lvl, rcd, BlockType.STOPCONTACT, 1.0, 0.2)
        p = p1
        assertNotNull(item); assertNotNull(k)
        val newK = p.root.find(k!!)!!
        assertEquals(BlockType.AUTOMAAT, newK.type); assertEquals(20, newK.ampere); assertEquals(2.5, newK.cableSection)
        assertEquals(rcd, p.root.parentOf(k)!!.id)
        assertEquals(item!!.blockId, newK.children.single().id)
        // an oven on the RCD gets its dedicated circuit
        val (p2, _, ovenK) = Plans.placeOn(p, lvl, rcd, BlockType.OVEN, 4.0, 3.8)
        p = p2
        assertEquals(BlockType.OVEN, p.root.find(ovenK!!)!!.children.single().type)
        // the socket moves to the other socket circuit; the empty macro circuit stays (empty, the check reports it)
        p = Plans.moveToCircuit(p, lvl, item.id, sockets)
        assertEquals(sockets, p.root.parentOf(item.blockId)!!.id)
        // a light can not go into an RCD directly, and nothing moves into itself
        val lamp = Block.create(BlockType.LICHTPUNT)
        p = p.mapRoots { it.insert(light, lamp) }
        assertNull(com.simpleelektrocad.core.model.Moves.parentFor(p, lamp.id, rcd, com.simpleelektrocad.core.model.Drop.INTO))
        assertEquals(p, com.simpleelektrocad.core.model.Moves.move(p, rcd, sockets, com.simpleelektrocad.core.model.Drop.INTO))
        // drop before a sibling: the light circuit goes after the socket circuit
        val before = p.root.find(rcd)!!.children.map { it.id }
        p = com.simpleelektrocad.core.model.Moves.move(p, light, sockets, com.simpleelektrocad.core.model.Drop.AFTER)
        val after = p.root.find(rcd)!!.children.map { it.id }
        assertEquals(before.size, after.size)
        assertEquals(after.indexOf(sockets) + 1, after.indexOf(light))
        assertTrue(com.simpleelektrocad.core.model.Moves.targets(p, lamp.id).any { it.id == sockets })
    }

    @Test
    fun outdoorDevicesNeed30mA() {
        var (p, light) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Living", 5.0, 4.0).first
        val sockets = p.root.circuits()[1].id
        // 0,6 m in front of the facade: on the outside of the wall; 5 m out in the garden: where it was put
        p = Plans.place(p, lvl, sockets, BlockType.STOPCONTACT, 2.0, 4.6).first
        p = Plans.place(p, lvl, light, BlockType.LICHTPUNT, 2.0, 9.0).first
        val (onWall, inGarden) = p.plan.levels.single().items
        assertEquals(4.05, onWall.y, 1e-9)
        assertEquals(9.0, inGarden.y, 1e-9)
        assertEquals(Plans.OUTDOOR, p.root.find(onWall.blockId)!!.room)
        // both circuits are outdoors now and not under 30 mA
        val f = RuleEngine.check(p).filter { it.ruleId == "WET_30MA" }.map { it.blockId }
        assertTrue(sockets in f && light in f, f.toString())
        // a room named terrace counts too, without a plan
        assertTrue(com.simpleelektrocad.core.model.Standards.isOutdoor("Terras"))
        PlanLayout().sheet(p, p.plan.levels.single(), null)
    }

    @Test
    fun bathroomVolumesAreChecked() {
        var (p, _) = base()
        val lvl = p.plan.levels.single().id
        // "Berging" is not a wet name: the bath makes it one
        p = Plans.addRoom(p, lvl, "Berging", 3.0, 2.5).first
        p = Plans.addObject(p, lvl, com.simpleelektrocad.core.model.ObjectPreset.BATH, 0.85, 0.4).first
        p = Plans.addObject(p, lvl, com.simpleelektrocad.core.model.ObjectPreset.SINK, 2.5, 2.3).first
        val socketCircuit = p.root.circuits()[1].id
        // in volume 2 (0,3 m right of the bath, on the top wall), in volume 3, next to the washbasin
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 2.0, 0.1).first
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 0.1, 2.0).first
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 2.9, 2.0).first
        val lv = p.plan.levels.single()
        val items = lv.items
        assertEquals(2, com.simpleelektrocad.core.model.WetZones.volumeAt(lv, items[0].x, items[0].y)!!.first)
        assertEquals(3, com.simpleelektrocad.core.model.WetZones.volumeAt(lv, items[1].x, items[1].y)!!.first)
        val f = RuleEngine.check(p)
        assertTrue(f.any { it.ruleId == "WET_VOLUME" && it.severity == Severity.ERROR && it.blockId == items[0].blockId }, f.toString())
        assertTrue(f.any { it.ruleId == "WET_SPLASH" && it.blockId == items[2].blockId }, f.toString())
        // the circuit is not under 30 mA: the room with a bath asks for it
        assertTrue(f.any { it.ruleId == "WET_30MA" && it.blockId == socketCircuit }, f.toString())
        val sheet = PlanLayout().sheet(p, lv, null).first
        assertTrue(sheet.shapes.any { it is com.simpleelektrocad.core.render.Shape.Text && it.text == "V2" })
        assertTrue(sheet.shapes.any { it is com.simpleelektrocad.core.render.Shape.Text && it.text.startsWith("Natte zone") })
    }

    @Test
    fun roomsDoorsAndFurnitureAreDragged() {
        var (p, _) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Keuken", 4.0, 3.0).first
        p = Plans.addRoom(p, lvl, "Living", 5.0, 3.0).first
        val (k, l) = p.plan.levels.single().rooms
        p = Plans.updateRoom(p, lvl, k.copy(openings = listOf(PlanOpening(kind = OpeningKind.DOOR, side = WallSide.S, offset = 1.0, width = 0.9))))
        val socketCircuit = p.root.circuits()[1].id
        p = Plans.place(p, lvl, socketCircuit, BlockType.STOPCONTACT, 2.0, 2.9).first
        // resize the kitchen to the right: sticks to the living's left wall is not possible (it is there), so 4,5
        p = Plans.dragRoom(p, lvl, k.id, setOf(WallSide.S), 0.0, 0.52)
        val k2 = p.plan.levels.single().rooms.first { it.id == k.id }
        assertEquals(3.5, k2.h, 1e-9)
        // the socket stays against the bottom wall
        assertEquals(3.5, p.plan.levels.single().items.single().y, 0.1)
        // moving the living room down: it sticks to the kitchen's bottom
        p = Plans.dragRoom(p, lvl, l.id, WallSide.entries.toSet(), 0.0, 0.45)
        assertEquals(0.5, p.plan.levels.single().rooms.first { it.id == l.id }.y, 1e-9)
        // the door slides and widens
        val door = p.plan.levels.single().rooms.first { it.id == k.id }.openings.single()
        p = Plans.dragOpening(p, lvl, k.id, door.id, com.simpleelektrocad.core.model.PlanTarget.Part.BODY, 0.52)
        p = Plans.dragOpening(p, lvl, k.id, door.id, com.simpleelektrocad.core.model.PlanTarget.Part.END, 0.1)
        val d2 = p.plan.levels.single().rooms.first { it.id == k.id }.openings.single()
        assertEquals(1.5, d2.offset, 1e-9); assertEquals(1.0, d2.width, 1e-9)
        // hit test: the door in the wall, the room only when selected
        val lv = p.plan.levels.single()
        assertTrue(Plans.hit(p, lv, 1.7, 3.5, 0.1, null) is com.simpleelektrocad.core.model.PlanTarget.Opening)
        assertNull(Plans.hit(p, lv, 1.0, 1.5, 0.1, null))
        assertEquals(com.simpleelektrocad.core.model.PlanTarget.Room(k.id, WallSide.entries.toSet()), Plans.hit(p, lv, 1.0, 1.5, 0.1, k.id))
        // furniture: added, moved, resized, turned, drawn dashed
        val (p2, bed) = Plans.addObject(p, lvl, com.simpleelektrocad.core.model.ObjectPreset.BED, 2.0, 1.5)
        p = p2
        assertTrue(Plans.hit(p, p.plan.levels.single(), 2.0, 1.5, 0.1, null) is com.simpleelektrocad.core.model.PlanTarget.Obj)
        p = Plans.dragObject(p, lvl, bed!!.id, WallSide.entries.toSet(), 1.0, 0.0)
        p = Plans.dragObject(p, lvl, bed.id, setOf(WallSide.E), 0.2, 0.0)
        p = Plans.rotateObject(p, lvl, bed.id)
        val o = p.plan.levels.single().objects.single()
        assertEquals(2.0, o.w, 1e-9); assertEquals(1.8, o.h, 1e-9)
        val drawing = PlanLayout().sheet(p, p.plan.levels.single(), PlanLayout.OBJECT_PREFIX + o.id).first
        assertTrue(drawing.hitBoxes.any { it.blockId == PlanLayout.OBJECT_PREFIX + o.id })
        assertEquals(p.plan, ProjectJson.decode(ProjectJson.encode(p)).plan)
    }

    @Test
    fun twoWayChainIsBuiltFromPlacements() {
        var (p, k) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Hal", 6.0, 2.0).first
        fun put(t: BlockType, x: Double) { p = Plans.place(p, lvl, k, t, x, 1.0).first }
        put(BlockType.WISSELSCHAKELAAR, 0.2)
        put(BlockType.LICHTPUNT, 2.0)
        put(BlockType.LICHTPUNT, 4.0)
        put(BlockType.KRUISSCHAKELAAR, 3.0)
        put(BlockType.WISSELSCHAKELAAR, 5.8)
        val first = p.root.find(k)!!.children.single()
        assertEquals(BlockType.WISSELSCHAKELAAR, first.type)
        val kruis = first.children.single { it.type.isMultiWay }
        assertEquals(BlockType.KRUISSCHAKELAAR, kruis.type)
        val last = kruis.children.single()
        assertEquals(BlockType.WISSELSCHAKELAAR, last.type)
        // the lights moved to the last switch of the chain
        assertEquals(2, last.children.count { it.type == BlockType.LICHTPUNT })
        assertTrue(first.children.none { it.type == BlockType.LICHTPUNT })
        val f = RuleEngine.check(p).map { it.ruleId }
        assertTrue("TWO_WAY_PAIR" !in f && "INTERMEDIATE_SWITCH" !in f && "STRUCT_CHILD" !in f, f.toString())
        // an intermediate switch without a two-way switch before it is refused
        val (other, item) = Plans.place(p, lvl, p.root.circuits()[1].id, BlockType.KRUISSCHAKELAAR, 1.0, 1.0)
        assertNull(item)
        assertEquals(p, other)
    }

    @Test
    fun removingASwitchKeepsItsLights() {
        var (p, k) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Slaapkamer", 4.0, 4.0).first
        p = Plans.place(p, lvl, k, BlockType.SCHAKELAAR, 0.2, 2.0).first
        p = Plans.place(p, lvl, k, BlockType.LICHTPUNT, 2.0, 2.0).first
        assertEquals(BlockType.LICHTPUNT, p.root.find(k)!!.children.single().children.single().type)
        val sw = p.plan.levels.single().items.first()
        p = Plans.removeItem(p, lvl, sw.id)
        assertEquals(BlockType.LICHTPUNT, p.root.find(k)!!.children.single().type)
    }

    @Test
    fun boardMarkAndOpenings() {
        var (p, k) = base()
        val lvl = p.plan.levels.single().id
        val (p1, room) = Plans.addRoom(p, lvl, "Hal", 2.0, 4.0)
        p = Plans.updateRoom(p1, lvl, room!!.copy(openings = listOf(
            PlanOpening(side = WallSide.S, offset = 1.8, width = 0.9),          // too far: fitted into the wall
            PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.W, offset = 1.0, width = 1.0),
        )))
        val fitted = p.plan.levels.single().rooms.single().openings.first().fitted(p.plan.levels.single().rooms.single())
        assertEquals(1.1, fitted.offset, 1e-9)
        // the board of the circuit is placed once; placing it again moves it; removing it keeps the schema
        p = Plans.place(p, lvl, k, BlockType.VERDEELBORD, 1.9, 1.0).first
        p = Plans.place(p, lvl, k, BlockType.VERDEELBORD, 1.9, 2.0).first
        val items = p.plan.levels.single().items
        assertEquals(1, items.size)
        assertEquals(p.root.id, items.single().blockId)
        val before = p.root
        p = Plans.removeItem(p, lvl, items.single().id)
        assertEquals(before, p.root)
        // a socket next to the window is not put into it: the sheet still draws, with the board in the legend
        p = Plans.place(p, lvl, k, BlockType.STOPCONTACT, 0.2, 1.5).first
        p = Plans.place(p, lvl, k, BlockType.VERDEELBORD, 1.9, 2.0).first
        val (drawing, _) = PlanLayout().sheet(p, p.plan.levels.single(), null)
        assertTrue(drawing.shapes.any { it is com.simpleelektrocad.core.render.Shape.Text && it.text == "Verdeelbord" })
        assertEquals(p.plan, ProjectJson.decode(ProjectJson.encode(p)).plan)
    }

    @Test
    fun planSheetsAreDrawnAndSaved() {
        var (p, k) = base()
        val lvl = p.plan.levels.single().id
        p = Plans.addRoom(p, lvl, "Keuken", 4.0, 3.5).first
        p = Plans.place(p, lvl, k, BlockType.LICHTPUNT, 2.0, 1.5).first
        val (drawing, sheet) = PlanLayout().sheet(p, p.plan.levels.single(), null)
        assertTrue(drawing.hitBoxes.any { it.blockId.startsWith(PlanLayout.ITEM_PREFIX) })
        assertTrue(drawing.hitBoxes.any { it.blockId.startsWith(PlanLayout.ROOM_PREFIX) })
        assertEquals(25, sheet.ratio)
        val (mx, my) = sheet.toMetres(sheet.toSheet(2.0, 1.5).first, sheet.toSheet(2.0, 1.5).second)
        assertEquals(2.0, mx, 1e-3); assertEquals(1.5, my, 1e-3)
        val pages = EplanLayout().layout(p)
        assertTrue(pages.any { it.title == "Gelijkvloers" })
        // the plan survives a JSON round trip; items of deleted blocks are pruned
        val back = ProjectJson.decode(ProjectJson.encode(p))
        assertEquals(p.plan, back.plan)
        val blockId = p.plan.levels.single().items.single().blockId
        val pruned = Plans.prune(p.mapRoots { it.remove(blockId) })
        assertTrue(pruned.plan.levels.single().items.isEmpty())
    }
}

class TwoWayTextTest {
    @Test
    fun generatorBuildsTwoWayChainFromText() {
        val r = TextParser.parse("Hal: 2 wisselschakelaars, kruisschakelaar, 3 lichtpunten")
        val root = SchemaGenerator.generate(r.spec)
        val starts = root.walk().filter { it.type == BlockType.WISSELSCHAKELAAR }.toList()
        assertEquals(2, starts.size)
        assertNotNull(root.walk().firstOrNull { it.type == BlockType.KRUISSCHAKELAAR })
        val f = RuleEngine.check(root).map { it.ruleId }
        assertTrue("TWO_WAY_PAIR" !in f && "INTERMEDIATE_SWITCH" !in f && "STRUCT_CHILD" !in f, f.toString())
    }

    @Test
    fun newFieldsSurviveJson() {
        val p = Project(earthResistanceOhm = 42.0, ikMaxKa = 4.5, checks = CheckProfile.STRICT, earthing = "TT")
            .let { it.copy(root = it.root.copy(children = it.root.children.map { c -> c.copy(breakingCapacityKa = 6.0, installMethod = "OPBOUW", bundled = 3, ambientC = 40) })) }
        assertEquals(p, ProjectJson.decode(ProjectJson.encode(p)))
    }
}

class ExampleWithPlanTest {
    @Test
    fun houseWithPlanIsConsistentAndClean() {
        val p = Examples.houseWithPlan()
        val errors = RuleEngine.check(p).filter { it.severity != Severity.INFO }
        assertTrue(errors.isEmpty(), errors.joinToString("\n") { "${it.ruleId}: ${it.message}" })
        // every item points to a block, and no block shows more items than its count
        val items = p.plan.levels.flatMap { it.items }
        assertTrue(items.all { p.findBlock(it.blockId) != null })
        assertTrue(items.groupBy { it.blockId }.all { (id, l) -> l.size <= p.findBlock(id)!!.count })
        val dir = java.io.File("build/visual").apply { mkdirs() }
        EplanLayout().layout(p).forEachIndexed { i, d ->
            java.io.File(dir, "plan_house_p${i + 1}.svg").writeText(com.simpleelektrocad.core.render.SvgExporter.toSvg(d))
        }
        java.io.File(dir, "plan_house.dxf").writeText(DxfExporter.toDxf(EplanLayout().layout(p)))
        Examples.all.forEachIndexed { e, ex ->
            EplanLayout().layout(ex.build()).forEachIndexed { i, d ->
                java.io.File(dir, "ex${e + 1}_p${i + 1}.svg").writeText(com.simpleelektrocad.core.render.SvgExporter.toSvg(d))
            }
        }
    }
}

class CompactAiTest {
    @Test
    fun designAnswerWithNoiseIsParsed() {
        val answer = """Sure! Here is the JSON:
            ```json
            {"items":[{"room":"Keuken","type":"STOPCONTACT","count":6},{"room":"Keuken","type":"oven","count":1},
            {"room":"Badkamer","type":"LICHTPUNT","count":"2"},{"room":"Badkamer","type":"TOASTER","count":1},],
            "mainAmpere":"40 A","threePhase":false,"notes":"Принято: ввод 40 A"}
            ```"""
        val d = com.simpleelektrocad.core.ai.CompactAi.parseDesign(answer)
        assertEquals(listOf("Keuken", "Badkamer"), d.spec.rooms.map { it.name })
        assertEquals(BlockType.OVEN, d.spec.rooms[0].items[1].type)
        assertEquals(2, d.spec.rooms[1].items.single().count)
        assertEquals(40, d.spec.mainAmpere)
        assertTrue(d.notes.contains("40"))
    }

    @Test
    fun cutOffPhotoAnswerKeepsCompleteDevices() {
        val answer = """{"board":"BORD","mainAmpere":40,"threePhase":false,"devices":[
            {"ref":"d1","parent":"","kind":"AANSLUITING","A":40},
            {"ref":"d2","parent":"d1","kind":"DIFFERENTIEEL","A":40,"mA":300,"rcd":"A"},
            {"ref":"d3","parent":"d2","kind":"AUTOMAAT","A":20,"poles":2,"curve":"C","cable":"XVB 3G2,5"},
            {"ref":"d4","parent":"d3","kind":"STOPCONTACT","count":4,"room":"Keuken"},
            {"ref":"d5","parent":"d2","kind":"AUTOMA"""
        val r = com.simpleelektrocad.core.ai.CompactAi.parsePhoto(answer)
        assertEquals(4, r.deviceCount)
        assertTrue(r.notes.contains("обрезан"))
        val k = r.root.walk().first { it.type == BlockType.AUTOMAAT }
        assertEquals(20, k.ampere)
        assertEquals(4, k.walk().first { it.type == BlockType.STOPCONTACT }.count)
    }

    @Test
    fun reviewPromptStaysSmall() {
        val p = Examples.all.first().build()
        val prompt = com.simpleelektrocad.core.ai.CompactAi.reviewPrompt(p, RuleEngine.check(p), "Что с ванной?")
        assertTrue(prompt.length < 6000, "prompt length ${prompt.length}")
        assertTrue(prompt.contains("ЛИНИИ"))
    }
}
