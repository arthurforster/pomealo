package app.mealie.client.ui.screens

import android.app.Application
import android.content.ComponentName
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.Navigator
import app.mealie.client.ui.Route
import app.mealie.client.ui.dish
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Closing a recipe by pulling it down, with the real navigation but without its content. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class PullToCloseTest {
    /** The empty activity is not in the app's manifest. */
    @get:Rule(order = 0)
    val activity =
        object : ExternalResource() {
            override fun before() {
                val app = RuntimeEnvironment.getApplication()
                shadowOf(app.packageManager)
                    .addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
            }
        }

    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private val stack = mutableStateListOf<NavKey>(Route.Home)
    private val nav = Navigator(stack)
    private val first = Route.Dish("1", "first", "First", null, "new")
    private val second = Route.Dish("2", "second", "Second", null, "new")
    private lateinit var motion: DishMotion

    @Before
    fun start() {
        rule.setContent {
            CompositionLocalProvider(LocalNav provides nav) {
                NavDisplay(
                    stack,
                    onBack = { nav.back() },
                    entryProvider =
                        entryProvider {
                            entry<Route.Home> { Box(Modifier.fillMaxSize()) }
                            entry<Route.Dish>(metadata = dish) { Page(it) }
                        },
                )
            }
        }
        rule.mainClock.autoAdvance = false
    }

    @Composable
    private fun Page(route: Route.Dish) {
        val list = rememberLazyListState()
        motion = rememberDishMotion(route, 300.dp, list)
        LazyColumn(Modifier.fillMaxSize().nestedScroll(motion.stretch), list) {
            items(20) { Spacer(Modifier.fillMaxWidth().height(100.dp)) }
        }
    }

    @Test
    fun `pulling down closes the recipe`() {
        open(first)
        pull()
        assertEquals(listOf(Route.Home), stack.toList())
    }

    @Test
    fun `touching a recipe that is closing does not block the way back`() {
        open(first)
        pull()
        // Still on its way out when the finger pulls once more and stays down.
        drag()
        pass(3000)
        touch { up() }

        open(second)
        pull()
        assertEquals(listOf(Route.Home), stack.toList())

        pass(3000)
        open(first)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        pass(100)
        assertEquals(listOf(Route.Home), stack.toList())
    }

    @Test
    fun `a page that opens during the pull does not block the way back`() {
        open(first)
        drag()
        open(second)
        touch { up() }
        pass(1000)
        pull()
        assertEquals(listOf(Route.Home, first), stack.toList())
    }

    @Test
    fun `a recipe reopened while closing returns to its place`() {
        open(first)
        pull()
        open(first)
        assertEquals(0f, motion.stretch.pull)
    }

    private fun open(route: Route) {
        rule.runOnUiThread { nav.go(route) }
        pass(3000)
    }

    private fun drag() {
        touch { down(Offset(centerX, height * 0.2f)) }
        repeat(10) {
            touch { moveBy(Offset(0f, height * 0.06f)) }
            pass(16)
        }
    }

    private fun pull() {
        drag()
        touch { up() }
        pass(48)
    }

    private fun touch(block: androidx.compose.ui.test.TouchInjectionScope.() -> Unit) {
        rule.onNode(isRoot()).performTouchInput(block)
    }

    private fun pass(ms: Long) =
        repeat((ms / 16).toInt()) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            rule.mainClock.advanceTimeBy(16)
        }
}
