package app.mealie.client.data

import android.app.AlarmManager
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class TimerCenterTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))

    private fun timers(exact: Boolean): TimerCenter {
        ShadowAlarmManager.setCanScheduleExactAlarms(exact)
        return TimerCenter(context)
    }

    @Test
    fun oneExactAlarmWithPermission() {
        val timers = timers(exact = true)
        timers.start("a", "Pasta", "Pesto", 60)
        assertEquals(1, alarms.scheduledAlarms.size)
        assertFalse(timers.shouldAskForExact())
    }

    @Test
    fun withoutPermissionTheAppRingsItself() {
        val timers = timers(exact = false)
        timers.start("a", "Pasta", "Pesto", 60)
        assertEquals(2, alarms.scheduledAlarms.size)
        // Whichever comes first silences the other.
        timers.onAlarm(timers.timers.value.single().id)
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test
    fun permissionReplacesTheMakeshiftAlarms() {
        val timers = timers(exact = false)
        timers.start("a", "Pasta", "Pesto", 60)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        timers.reschedule()
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun removingOrPausingCancelsEverything() {
        val timers = timers(exact = false)
        timers.start("a", "Pasta", "Pesto", 60)
        val id = timers.timers.value.single().id
        timers.toggle(id)
        assertEquals(0, alarms.scheduledAlarms.size)
        timers.toggle(id)
        assertEquals(2, alarms.scheduledAlarms.size)
        timers.remove(id)
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test
    fun asksOnlyOnce() {
        assertTrue(timers(exact = false).shouldAskForExact())
        assertFalse(timers(exact = false).shouldAskForExact())
    }
}
