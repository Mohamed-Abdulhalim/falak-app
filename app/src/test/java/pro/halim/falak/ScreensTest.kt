package pro.halim.falak

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pro.halim.falak.data.Entry
import pro.halim.falak.data.Progress
import pro.halim.falak.data.ProgressCodec
import pro.halim.falak.data.Review
import pro.halim.falak.data.Sky
import pro.halim.falak.ui.LocalEager
import pro.halim.falak.ui.LocalMotion

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h873dp-420dpi")
class ScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val today = LocalDate.now().toEpochDay()
    private lateinit var model: FalakViewModel

    private fun start(progress: Progress? = null, motion: Boolean = false) {
        if (progress != null) {
            app.getSharedPreferences("falak", Context.MODE_PRIVATE).edit()
                .putString("progress", ProgressCodec.encode(progress)).commit()
        }
        model = FalakViewModel(app)
        rule.setContent {
            CompositionLocalProvider(LocalMotion provides motion, LocalEager provides true) { FalakApp(model) }
        }
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        val file = File("build/shots/$name.png").apply { parentFile!!.mkdirs() }
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun swipe() {
        rule.onRoot().performTouchInput { swipeUp(startY = height * 0.75f, endY = height * 0.3f, durationMillis = 180) }
        rule.waitForIdle()
    }

    private fun visible(text: String) = rule.onAllNodesWithText(text).let { all ->
        val at = all.fetchSemanticsNodes().indices.first { all[it].isDisplayed() }
        all[at]
    }

    private fun tap(text: String) = visible(text).performClick()

    @Test
    fun aFirstNight() {
        start()
        shot("1-welcome")
        tap("Ask me")
        shot("2-question")
        tap("There are more pages to ask for")
        tap("The key")
        tap("The rest go out, and it’s set aside")
        tap("You to slow down")
        tap("No, a timeout means it failed")
        shot("3-question-dark")
        tap("Remembering the order’s ID")
        rule.onNodeWithText("You start under the village sky").assertIsDisplayed()
        shot("4-placed")
        tap("Show me the first fault")
        rule.onNodeWithText("1 of 3").assertIsDisplayed()
        shot("5-idle")
        tap("Make invoice")
        assertEquals(12, model.progress.lit.size)
        tap("Run it")
        shot("6-broken")
        tap("Make invoice")
        rule.onNodeWithText("Close. A check here stops", substring = true).assertIsDisplayed()
        shot("7-wrong")
        tap("Order arrives")
        rule.onNodeWithText("The second copy stops at the door. One order, one invoice.").assertIsDisplayed()
        shot("8-fixed")
        assertEquals(13, model.progress.lit.size)
        tap("Why it works")
        rule.onNodeWithText("Expect everything twice").assertIsDisplayed()
        shot("9-why")
        tap("Back to the sky")
        swipe()
        rule.onNodeWithText("2 of 3").assertIsDisplayed()
        swipe()
        swipe()
        rule.onNodeWithText("Done tonight").assertIsDisplayed()
        shot("10-closing")
        tap("Open the map")
        shot("11-map")
        rule.onNodeWithText("Update faults").performScrollTo()
        shot("12-map-end")
        assertEquals(model.progress, ProgressCodec.decode(app.getSharedPreferences("falak", Context.MODE_PRIVATE).getString("progress", null)))
    }

    @Test
    fun aMissedReviewComesBackTomorrow() {
        start(Progress(placed = true, day = today - 1, learned = mapOf("pages" to Review(1, today))))
        rule.onNodeWithText("You fixed this one before. Tap the star you’d fix.").assertIsDisplayed()
        shot("13-review")
        tap("Fill the sheet")
        tap("Get customers")
        rule.onNodeWithText("It comes back tomorrow.", substring = true).assertIsDisplayed()
        assertEquals(Review(0, today + 1), model.progress.learned["pages"])
    }

    @Test
    fun aRememberedReviewWaitsLonger() {
        start(Progress(placed = true, day = today - 1, learned = mapOf("pages" to Review(1, today))))
        tap("Get customers")
        rule.onNodeWithText("Right first time.", substring = true).assertIsDisplayed()
        shot("14-remembered")
        assertEquals(Review(2, today + 21), model.progress.learned["pages"])
    }

    @Test
    fun anyStarOnTheMapCanBePlayed() {
        start(Progress(placed = true))
        tap("Map")
        rule.onNodeWithText("Two runs at once").performScrollTo().performClick()
        rule.onNodeWithText("One ticket left. Two people bought it.").assertIsDisplayed()
        tap("Run it")
        tap("Any left?")
        assertTrue("race" in model.progress.lit)
        shot("15-visit")
        rule.onAllNodesWithText("Close")[0].performClick()
        rule.onNodeWithText("1 of 24").assertExists()
    }

    @Test
    fun settingsAreDropdowns() {
        start(Progress(placed = true))
        tap("Map")
        rule.onNodeWithText("3 new faults").performScrollTo().performClick()
        tap("5 new faults")
        assertEquals(5, model.progress.size)
        rule.onNodeWithText("Find my sky again").performScrollTo().performClick()
        rule.onNodeWithText("Find your sky").assertIsDisplayed()
        assertFalse(model.progress.placed)
    }

    @Test
    fun aSlowShortSwipeStillTurnsThePage() {
        start(Progress(placed = true))
        rule.onRoot().performTouchInput { swipeUp(startY = height * 0.75f, endY = height * 0.5f, durationMillis = 2500) }
        rule.onNodeWithText("2 of 3").assertIsDisplayed()
    }

    @Test
    fun theRunPlaysOutBeforeItAsks() {
        rule.mainClock.autoAdvance = false
        start(Progress(placed = true, day = today, deck = listOf(Entry("row", false))), motion = true)
        rule.mainClock.advanceTimeBy(500)
        val night = model.night(Entry("row", false), false)
        tap("Run it")
        rule.mainClock.advanceTimeBy(200)
        assertEquals(Stage.Running, night.stage)
        listOf(1500, 3000, 4500).forEach { ms ->
            night.began = rule.mainClock.currentTime * 1_000_000L - ms * 1_000_000L
            rule.mainClock.advanceTimeBy(48)
            rule.runOnUiThread {
                val view = rule.activity.window.decorView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                File("build/shots").mkdirs()
                File("build/shots/run-$ms.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        rule.mainClock.advanceTimeBy(30_000)
        assertEquals(Stage.Broken, night.stage)
        visible("It stopped at number three and everyone behind it waited. Which star do you fix?")
        tap("Send email")
        rule.mainClock.advanceTimeBy(500)
        assertEquals(Stage.Fixed, night.stage)
    }

    private fun everyFault(prefix: String) {
        val pack = FalakViewModel(app).pack
        start(Progress(placed = true, day = today, deck = pack.faults.map { Entry(it.id, false) }, size = 5))
        pack.faults.forEachIndexed { i, fault ->
            rule.onNodeWithText("${i + 1} of 24").assertIsDisplayed()
            tap("Run it")
            shot("$prefix-${"%02d".format(i + 1)}a-${fault.id}")
            val longest = fault.wrong.maxBy { it.value.length }.key
            tap(fault.broken.byId.getValue(longest).name)
            visible(fault.wrong.getValue(longest))
            shot("$prefix-${"%02d".format(i + 1)}b-${fault.id}")
            tap(fault.broken.byId.getValue(fault.fix).name)
            visible(fault.done)
            shot("$prefix-${"%02d".format(i + 1)}c-${fault.id}")
            tap("Why it works")
            shot("$prefix-${"%02d".format(i + 1)}d-${fault.id}")
            tap("Back to the sky")
            swipe()
        }
        assertEquals(24, model.progress.lit.size)
        shot("$prefix-25-all-lit")
    }

    @Test
    fun everyFaultCanBeFixed() = everyFault("all")

    @Test
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    fun everyFaultCanBeFixedOnASmallPhone() = everyFault("small")

    @Test
    fun everySkyClosesTheNight() {
        assertEquals(4, Sky.entries.size)
        start(Progress(placed = true, day = today, learned = FalakViewModel(app).pack.faults.associate { it.id to Review(3, today + 9) }))
        rule.onNodeWithText("The whole sky is lit").assertIsDisplayed()
        shot("16-all-lit")
    }
}
