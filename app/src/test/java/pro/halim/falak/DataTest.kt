package pro.halim.falak

import android.app.Application
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pro.halim.falak.data.BadPack
import pro.halim.falak.data.Entry
import pro.halim.falak.data.FaultStore
import pro.halim.falak.data.PackParser
import pro.halim.falak.data.Progress
import pro.halim.falak.data.ProgressCodec
import pro.halim.falak.data.Review
import pro.halim.falak.data.Scheduler
import pro.halim.falak.data.Simulation
import pro.halim.falak.data.Sky
import pro.halim.falak.data.UpdateResult
import pro.halim.falak.ui.Field
import pro.halim.falak.ui.Placement

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DataTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val text = context.assets.open("faults.json").bufferedReader().use { it.readText() }
    private val pack = PackParser.parse(text)
    private val faults = pack.faults

    private fun newer(edit: (JSONObject) -> Unit = {}): String {
        val root = JSONObject(text).put("version", pack.version + 1)
        val list = root.getJSONArray("faults")
        list.put(JSONObject(list.getJSONObject(0).toString()).put("id", "brand-new"))
        edit(root)
        return root.toString()
    }

    @Test
    fun everySkyHasSixFaultsInOrder() {
        assertEquals(Sky.entries.flatMap { sky -> List(6) { sky } }, faults.map { it.sky })
        assertFalse(text.contains("\u2014"))
    }

    @Test
    fun labelsNeverCollide() {
        val fields = listOf(
            Field(IntSize(393, 873), 1f, 90f, 537f),
            Field(IntSize(360, 640), 1f, 78f, 368f),
        )
        for (field in fields) for (fault in faults) for (scene in listOf(fault.broken, fault.fixed, Simulation.mirror(fault.broken), Simulation.mirror(fault.fixed))) {
            val boxes = scene.stars.map { star ->
                val half = star.name.length * 7.6f / 2
                val y = field.y(star)
                val top = if (Simulation.labelAbove(star, scene)) y - 45 else y + 23
                assertTrue("${fault.id} ${star.name} off screen", field.x(star) - half >= 4 && field.x(star) + half <= field.size.width - 4)
                assertTrue("${fault.id} ${star.name} in header", top >= field.top)
                assertTrue("${fault.id} ${star.name} in land", top + 20 <= field.land)
                listOf(field.x(star) - half, top, field.x(star) + half, top + 20)
            }
            for (i in boxes.indices) for (j in boxes.indices) {
                if (i == j) continue
                val a = boxes[i]
                val b = boxes[j]
                assertFalse("${fault.id} ${field.size}: ${scene.stars[i].name} over ${scene.stars[j].name}", i < j && a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3])
                val x = field.x(scene.stars[j])
                val y = field.y(scene.stars[j])
                assertFalse("${fault.id} ${field.size}: ${scene.stars[i].name} covers star ${scene.stars[j].name}", x + 8 > a[0] && x - 8 < a[2] && y + 8 > a[1] && y - 8 < a[3])
            }
        }
    }

    @Test
    fun simulationsMatchTheirStories() {
        faults.forEach { fault ->
            for (scene in listOf(fault.broken, fault.fixed)) {
                val length = Simulation.duration(scene)
                assertTrue("${fault.id} $length", length in 1.5f..12f)
                scene.signals.forEach { assertTrue(Simulation.at(scene, it, length) != null) }
            }
        }
        fun arrivals(id: String, fixed: Boolean, star: Char) = pack.byId.getValue(id).let { if (fixed) it.fixed else it.broken }
            .let { scene -> scene.signals.count { s -> Simulation.at(scene, s, 60f)!!.arrived == star } }
        fun passes(id: String, fixed: Boolean, star: Char) = pack.byId.getValue(id).let { if (fixed) it.fixed else it.broken }
            .signals.sumOf { s -> s.path.count { it == star } }
        assertEquals(2, passes("twice", false, 'c'))
        assertEquals(1, passes("twice", true, 'c'))
        assertEquals(2, passes("race", false, 'd'))
        assertEquals(1, passes("race", true, 'd'))
        assertEquals(2, arrivals("row", false, 'c'))
        assertEquals(5, arrivals("row", true, 'c'))
        assertEquals(0, passes("silent", false, 'b'))
        assertEquals(2, passes("half", false, 'b'))
        assertEquals(1, passes("half", true, 'b'))
    }

    @Test
    fun placementStopsAtTheFirstSkyYouMiss() {
        val right = pack.test.map { it.answer }
        val wrong = pack.test.map { (it.answer + 1) % it.options.size }
        assertEquals(3, Placement.level(pack.test, right))
        assertEquals(0, Placement.level(pack.test, wrong.take(2)))
        assertTrue(Placement.over(pack.test, listOf(right[0], wrong[1])))
        assertEquals(1, Placement.level(pack.test, right.take(2) + wrong[2] + right[3]))
        assertTrue(Placement.over(pack.test, right.take(2) + wrong[2] + right[3]))
        assertFalse(Placement.over(pack.test, right.take(2) + wrong[2]))
        assertFalse(Placement.over(pack.test, right.take(4)))
        assertTrue(Placement.over(pack.test, right))
    }

    @Test
    fun placementLightsTheEasierSkies() {
        val p = Scheduler.place(Progress(), faults, 2, 100)
        assertEquals(12, p.lit.size)
        assertEquals(listOf("twice", "queues", "half"), p.deck.map { it.id })
        val again = Scheduler.place(Scheduler.solve(p, "twice", false, 100), faults, 0, 100)
        assertEquals(setOf("twice"), again.lit)
    }

    @Test
    fun fixedFaultsComeBackAndUnfixedOnesWait() {
        var p = Scheduler.place(Progress(), faults, 0, 100)
        assertEquals(listOf("triggers", "fields", "pages"), p.deck.map { it.id })
        p = Scheduler.solve(p, "triggers", false, 100)
        assertEquals(p, Scheduler.open(p, faults, 100))
        p = Scheduler.open(p, faults, 101)
        assertEquals(listOf("fields", "pages", "else"), p.deck.map { it.id })
        p = Scheduler.open(p, faults, 103)
        assertEquals(Entry("triggers", true), p.deck.first())
        assertEquals(4, p.deck.size)
        assertEquals(110, Scheduler.solve(p, "triggers", true, 103).learned.getValue("triggers").due)
        val slipped = Scheduler.solve(Scheduler.miss(p, "triggers"), "triggers", true, 103)
        assertEquals(Review(0, 104), slipped.learned["triggers"])
        assertEquals(slipped, Scheduler.solve(slipped, "triggers", true, 103))
    }

    @Test
    fun practisingOnTheMapNeverCountsAgainstYou() {
        val p = Scheduler.place(Progress(), faults, 1, 100)
        assertEquals(p, Scheduler.miss(p, "triggers"))
        val solved = Scheduler.solve(p, "triggers", false, 100)
        assertFalse("triggers" in solved.known)
        assertEquals(103, solved.learned.getValue("triggers").due)
        assertEquals(solved.learned, Scheduler.solve(solved.copy(solved = emptySet()), "triggers", false, 101).learned)
    }

    @Test
    fun aFinishedSkyStillReviews() {
        val p = Scheduler.open(Progress(placed = true, learned = faults.associate { it.id to Review(3, 90) }), faults, 100)
        assertEquals(5, p.deck.size)
        assertTrue(p.deck.all { it.recall })
        assertTrue(Scheduler.open(Progress(placed = true, learned = faults.associate { it.id to Review(3, 200) }), faults, 100).deck.isEmpty())
    }

    @Test
    fun progressSurvivesARestartAndGarbage() {
        val p = Scheduler.miss(Scheduler.solve(Scheduler.place(Progress(size = 5), faults, 1, 100), "row", false, 100), "row").copy(position = 2)
        assertEquals(p, ProgressCodec.decode(ProgressCodec.encode(p)))
        assertEquals(Progress(), ProgressCodec.decode("{broken"))
    }

    @Test
    fun updateIsStoredAndUsedOffline() {
        val result = FaultStore(context) { newer() }.update(pack)
        assertEquals(1, (result as UpdateResult.Updated).added)
        val offline = FaultStore(context) { throw IOException() }
        assertEquals(pack.version + 1, offline.load().version)
        assertEquals(UpdateResult.Offline, offline.update(offline.load()))
    }

    @Test
    fun badUpdatesNeverReplaceGoodFaults() {
        fun fault(o: JSONObject, i: Int) = o.getJSONArray("faults").getJSONObject(i)
        val bad = listOf(
            "<html>404</html>",
            "{}",
            newer { it.put("schema", 2) },
            newer { it.put("faults", org.json.JSONArray()) },
            newer { fault(it, 4).remove("trap") },
            newer { fault(it, 4).put("id", "triggers") },
            newer { fault(it, 2).put("fix", "z") },
            newer { fault(it, 2).getJSONObject("wrong").remove("a") },
            newer { fault(it, 2).getJSONObject("broken").getJSONArray("packets").getJSONObject(0).put("path", "ac") },
            newer { fault(it, 2).getJSONArray("links").put("aq") },
            newer { fault(it, 2).getJSONArray("stars").getJSONObject(0).remove("x") },
            newer { it.getJSONArray("test").getJSONObject(0).put("answer", 9) },
        )
        bad.forEachIndexed { i, body ->
            assertEquals("$i", UpdateResult.Rejected, FaultStore(context) { body }.update(pack))
            assertEquals(pack, FaultStore(context) { body }.load())
        }
        assertEquals(UpdateResult.Current, FaultStore(context) { text }.update(pack))
    }

    @Test
    fun aDamagedDownloadFallsBackToTheBundledFaults() {
        File(context.filesDir, "faults.json").writeText("half a fi")
        assertEquals(pack, FaultStore(context) { "" }.load())
    }

    @Test
    fun aRemovedFaultLeavesTonight() {
        val p = Scheduler.place(Progress(), faults, 0, 100)
        val next = Scheduler.open(p, faults.drop(1), 100)
        assertNull(next.deck.firstOrNull { it.id == "triggers" })
        assertEquals(2, next.deck.size)
    }

    @Test
    fun signalsMoveSmoothly() {
        val scene = pack.byId.getValue("twice").broken
        val signal = scene.signals.first()
        var last = Simulation.at(scene, signal, signal.at)!!
        var t = signal.at
        while (last.arrived == null) {
            t += 0.016f
            val now = Simulation.at(scene, signal, t)!!
            assertTrue(abs(now.x - last.x) < 4 && abs(now.y - last.y) < 4)
            last = now
        }
        assertEquals('d', last.arrived)
    }

    @Test(expected = BadPack::class)
    fun emptyPackIsRefused() {
        PackParser.parse("""{"schema":1,"version":9,"faults":[],"test":[]}""")
    }
}
