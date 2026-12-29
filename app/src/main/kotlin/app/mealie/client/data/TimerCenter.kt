package app.mealie.client.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import app.mealie.client.MainActivity
import app.mealie.client.MealieApp
import app.mealie.client.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

@Serializable
data class CookTimer(
    val id: Int,
    val label: String,
    val recipeName: String,
    val key: String,
    val total: Long,
    val endsAt: Long,
    val pausedLeft: Long? = null,
) {
    fun leftMillis(now: Long = System.currentTimeMillis()): Long =
        (pausedLeft ?: (endsAt - now)).coerceAtLeast(0)

    val paused
        get() = pausedLeft != null

    fun done(now: Long = System.currentTimeMillis()) = !paused && now >= endsAt
}

class TimerCenter(private val context: Context) {
    private val prefs = context.getSharedPreferences("timers", Context.MODE_PRIVATE)
    private val ser = ListSerializer(CookTimer.serializer())
    private val alarms = context.getSystemService(AlarmManager::class.java)
    /** Alarms that only ring while the app is running, by the id of their timer. */
    private val bells = mutableMapOf<Int, AlarmManager.OnAlarmListener>()
    private val _timers = MutableStateFlow(load())
    val timers: StateFlow<List<CookTimer>> = _timers

    init {
        nameChannels()
    }

    /** Creates the channels. If they exist, they only get their name in the app's language. */
    fun nameChannels() {
        val running =
            NotificationChannel(
                RUNNING,
                context.getString(R.string.timer_channel_running),
                NotificationManager.IMPORTANCE_LOW,
            )
        val done =
            NotificationChannel(
                DONE,
                context.getString(R.string.timer_channel_done),
                NotificationManager.IMPORTANCE_HIGH,
            )
        done.setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
        )
        done.enableVibration(true)
        done.vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 600)
        context
            .getSystemService(NotificationManager::class.java)
            .createNotificationChannels(listOf(running, done))
    }

    fun find(key: String) = _timers.value.firstOrNull { it.key == key }

    fun start(key: String, label: String, recipeName: String, seconds: Long) {
        val id = (_timers.value.maxOfOrNull { it.id } ?: 100) + 1
        val t =
            CookTimer(
                id,
                label,
                recipeName,
                key,
                seconds * 1000,
                System.currentTimeMillis() + seconds * 1000,
            )
        _timers.value.filter { it.key == key }.forEach(::cancelAlarm)
        set(_timers.value.filterNot { it.key == key } + t)
        schedule(t)
    }

    fun toggle(id: Int) =
        change(id) { t ->
            if (t.paused)
                t.copy(endsAt = System.currentTimeMillis() + t.pausedLeft!!, pausedLeft = null)
                    .also(::schedule)
            else t.copy(pausedLeft = t.leftMillis()).also { cancelAlarm(it) }
        }

    fun addMinute(id: Int) =
        change(id) { t ->
            val left = t.leftMillis() + 60_000
            val n =
                t.copy(
                    total = maxOf(t.total, left),
                    endsAt = System.currentTimeMillis() + left,
                    pausedLeft = if (t.paused) left else null,
                )
            if (!n.paused) schedule(n)
            n
        }

    fun remove(id: Int) {
        _timers.value.firstOrNull { it.id == id }?.let(::cancelAlarm)
        NotificationManagerCompat.from(context).cancel(id)
        set(_timers.value.filterNot { it.id == id })
    }

    private fun change(id: Int, f: (CookTimer) -> CookTimer) =
        set(_timers.value.map { if (it.id == id) f(it) else it })

    private fun set(list: List<CookTimer>) {
        _timers.value = list
        prefs.edit { putString("list", MealieJson.encodeToString(ser, list)) }
        updateRunning()
    }

    private fun load(): List<CookTimer> = runCatching {
        MealieJson.decodeFromString(ser, prefs.getString("list", "[]")!!).filter {
            it.paused || it.endsAt > System.currentTimeMillis() - 600_000
        }
    }
        .getOrDefault(emptyList())

    private fun alarmIntent(t: CookTimer) =
        PendingIntent.getBroadcast(
            context,
            t.id,
            Intent(context, TimerReceiver::class.java).putExtra("id", t.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun canBeExact() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    /** True once in the app's life, and only if timers might ring late without the permission. */
    fun shouldAskForExact(): Boolean {
        if (canBeExact() || prefs.getBoolean(ASKED, false)) return false
        prefs.edit { putBoolean(ASKED, true) }
        return true
    }

    private fun schedule(t: CookTimer) {
        cancelAlarm(t)
        if (canBeExact()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.endsAt, alarmIntent(t))
            return
        }
        // This one may come minutes late, but it also comes if the app is gone by then. As long as
        // the app is running, a listener rings to the second without any permission.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.endsAt, alarmIntent(t))
        val bell = AlarmManager.OnAlarmListener { onAlarm(t.id) }
        bells[t.id] = bell
        alarms.setExact(AlarmManager.RTC_WAKEUP, t.endsAt, "timer", bell, null)
    }

    private fun cancelAlarm(t: CookTimer) {
        alarms.cancel(alarmIntent(t))
        bells.remove(t.id)?.let(alarms::cancel)
    }

    /** Sets all alarms again after the permission for exact ones was given. */
    fun reschedule() = _timers.value.filter { !it.paused && !it.done() }.forEach(::schedule)

    private fun open() =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )

    private fun canNotify() =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    private fun updateRunning() {
        val notifications = NotificationManagerCompat.from(context)
        val next = _timers.value.filter { !it.paused && !it.done() }.minByOrNull { it.endsAt }
        if (next == null || !canNotify()) {
            notifications.cancel(COUNTDOWN)
            return
        }
        notifications.notify(
            COUNTDOWN,
            NotificationCompat.Builder(context, RUNNING)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(next.label)
                .setContentText(next.recipeName)
                .setOngoing(true)
                .setSilent(true)
                // From Android 16 the system may show the timer prominently, for example as a live
                // chip in the status bar.
                .setRequestPromotedOngoing(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(next.endsAt)
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setContentIntent(open())
                .build(),
        )
    }

    fun onAlarm(id: Int) {
        val t = _timers.value.firstOrNull { it.id == id } ?: return
        // Whichever alarm came first, the other one must not ring again.
        cancelAlarm(t)
        if (canNotify()) {
            NotificationManagerCompat.from(context)
                .notify(
                    id,
                    NotificationCompat.Builder(context, DONE)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(context.getString(R.string.timer_done_named, t.label))
                        .setContentText(t.recipeName)
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setAutoCancel(true)
                        .setContentIntent(open())
                        .build(),
                )
        }
        updateRunning()
    }

    private companion object {
        const val RUNNING = "timer_running"
        const val DONE = "timer_done"
        const val ASKED = "askedForExact"

        /** Id of the notification for running timers. Finished ones use their own, from 101 up. */
        const val COUNTDOWN = 1
    }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timers = (context.applicationContext as MealieApp).timers
        if (intent.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)
            timers.reschedule()
        else timers.onAlarm(intent.getIntExtra("id", 0))
    }
}
