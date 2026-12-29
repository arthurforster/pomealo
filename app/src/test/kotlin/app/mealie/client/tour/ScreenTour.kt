package app.mealie.client.tour

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.mealie.client.MainActivity
import app.mealie.client.MealieApp
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.time.Duration
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager

/**
 * Uses the real app without an emulator against a real Mealie test server and saves screenshots.
 *
 * Only runs with a script, one instruction per line:
 * ```
 * ./gradlew :app:testDebugUnitTest --tests '*ScreenTour*' -Ptour.script=/path/tour.txt -Ptour.out=/path/images -Ptour.config=de-w360dp-h800dp-night-xhdpi
 * ```
 *
 * `tap Text` · `xy 180 400` · `hold x y ms` · `drag x1 y1 x2 y2 ms` (all in dp) · `down x y` ·
 * `move x y` · `up` · `type Text` · `field 1 Text` · `wait ms` · `until Text` · `gone Text` · `shot
 * name` · `back` · `dump`. Several matches: `tap Text#2`. `tap` scrolls down until the text is
 * visible. If a line fails, the tour goes on with the next one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], application = MealieApp::class)
class ScreenTour {
    @get:Rule val rule = createEmptyComposeRule()

    private val script = System.getProperty("tour.script")?.let(::File)
    private val out = File(System.getProperty("tour.out") ?: "build/tour").apply { mkdirs() }
    private val density
        get() = RuntimeEnvironment.getApplication().resources.displayMetrics.density

    private val failed = mutableListOf<String>()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun prepare() {
        FakeKeystore.install()
        // Load the graphics library once here. Otherwise two images do it at the same time in the
        // background, and the process crashes.
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val png =
            ByteArrayOutputStream()
                .also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                .toByteArray()
        bitmap.copyPixelsToBuffer(ByteBuffer.allocateDirect(64))
        bitmap.copyPixelsFromBuffer(ByteBuffer.allocate(64))
        File.createTempFile("tour", ".png")
            .apply { writeBytes(png) }
            .inputStream()
            .use { BitmapFactory.decodeFileDescriptor(it.fd) }
        BitmapFactory.decodeByteArray(png, 0, png.size)
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(png)))
    }

    @Test
    fun tour() {
        assumeTrue("Nothing to do without tour.script", script != null)
        System.getProperty("tour.config")?.let { RuntimeEnvironment.setQualifiers(it) }
        rule.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        script!!
            .readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("//") }
            .forEach { line ->
                println("TOUR $line")
                runCatching { run(line.substringBefore(' '), line.substringAfter(' ', "")) }
                    .onFailure {
                        println("TOUR ERROR ${it.message}")
                        failed += line
                        shot("error${failed.size}")
                    }
            }
        assert(failed.isEmpty()) { "Failed: $failed" }
    }

    private fun run(verb: String, rest: String) {
        val n = rest.split(' ').mapNotNull { it.toFloatOrNull() }
        when (verb) {
            "wait" -> pump(rest.toLong())
            "shot" -> shot(rest)
            "tap" -> center(seek(rest)).let { drag(it, it, 60) }
            "xy" -> dp(n[0], n[1]).let { drag(it, it, 60) }
            "hold" -> dp(n[0], n[1]).let { drag(it, it, n[2].toLong()) }
            "drag" -> drag(dp(n[0], n[1]), dp(n[2], n[3]), n[4].toLong())
            "down" -> {
                root().performTouchInput { down(dp(n[0], n[1])) }
                pump(16)
            }
            "move" -> {
                root().performTouchInput { moveTo(dp(n[0], n[1])) }
                pump(16)
            }
            "up" -> {
                root().performTouchInput { up() }
                pump(16)
            }
            "type" -> {
                rule.onAllNodes(hasSetTextAction())[0].performTextReplacement(rest)
                pump(200)
            }
            "field" -> {
                rule
                    .onAllNodes(hasSetTextAction())[n[0].toInt()]
                    .performTextReplacement(rest.substringAfter(' '))
                pump(200)
            }
            "until" -> until(rest) { all(rest).isNotEmpty() }
            "gone" -> until(rest) { all(rest).isEmpty() }
            // Notifications allowed, exact alarms not, as on a new phone.
            "timers" -> {
                shadowOf(RuntimeEnvironment.getApplication())
                    .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
                ShadowAlarmManager.setCanScheduleExactAlarms(false)
            }
            "back" -> {
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                pump(700)
            }
            "dump" ->
                nodes()
                    .filter { words(it).isNotEmpty() }
                    .forEach { println("DUMP ${place(it)} ${words(it)}") }
            else -> error("Unknown: $verb")
        }
    }

    /** Position and size in dp, such as `16,240 120x48`. */
    private fun place(n: SemanticsNode): String {
        fun dp(px: Float) = (px / density).toInt()
        val box = n.boundsInRoot
        return "${dp(box.left)},${dp(box.top)} ${dp(box.width)}x${dp(box.height)}"
    }

    /** Lets the app run for [ms]: frames by the test clock, network and storage in real time. */
    private fun pump(ms: Long) {
        repeat((ms / 16).toInt().coerceAtLeast(1)) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            rule.mainClock.advanceTimeBy(16)
        }
    }

    private fun until(what: String, ready: () -> Boolean) {
        val end = System.currentTimeMillis() + 15_000
        while (!ready()) {
            check(System.currentTimeMillis() < end) { "Did not appear or disappear: $what" }
            Thread.sleep(15)
            pump(48)
        }
        pump(500)
    }

    private fun drag(from: Offset, to: Offset, ms: Long) {
        root().performTouchInput { down(from) }
        val steps = (ms / 16).toInt().coerceAtLeast(1)
        for (i in 1..steps) {
            if (from != to)
                root().performTouchInput { moveTo(from + (to - from) * (i / steps.toFloat())) }
            pump(16)
        }
        root().performTouchInput { up() }
        pump(500)
    }

    private fun root() = rule.onAllNodes(isRoot())[0]

    private fun dp(x: Float, y: Float) = Offset(x * density, y * density)

    private fun center(n: SemanticsNode) = n.boundsInRoot.center

    private fun nodes(): List<SemanticsNode> =
        rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().flatMap(::walk)

    private fun walk(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::walk)

    private fun words(n: SemanticsNode) =
        listOfNotNull(
                n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
                n.config.getOrNull(SemanticsProperties.EditableText)?.text,
                n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")?.let {
                    "[$it]"
                },
                n.config.getOrNull(SemanticsActions.OnClick)?.label?.let { "<$it>" },
            )
            .joinToString(" ")
            .trim()

    private fun all(text: String): List<SemanticsNode> =
        nodes().filter { n -> n.size.height > 0 && words(n).contains(text, ignoreCase = true) }

    private fun find(rest: String): SemanticsNode {
        val text = rest.substringBefore('#')
        val nth = rest.substringAfter('#', "1").toInt()
        val hits = all(text)
        val exact = hits.filter { n ->
            words(n).trim('[', ']', '<', '>').equals(text, ignoreCase = true)
        }
        return (exact.ifEmpty { hits }).getOrNull(nth - 1) ?: error("Not found: $rest")
    }

    /** Like [find], but first scrolls down until the text is free on the screen. */
    private fun seek(rest: String): SemanticsNode {
        val h = root().fetchSemanticsNode().size.height
        repeat(14) {
            runCatching { find(rest) }
                .getOrNull()
                ?.takeIf { it.boundsInRoot.center.y in 0f..h * 0.98f }
                ?.let {
                    return it
                }
            drag(dp(180f, 560f), dp(180f, 260f), 240)
        }
        return find(rest)
    }

    private fun shot(name: String) {
        pump(16)
        val image = root().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
