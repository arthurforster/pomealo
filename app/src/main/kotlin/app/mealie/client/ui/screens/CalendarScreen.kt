package app.mealie.client.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Language
import app.mealie.client.data.MealType
import app.mealie.client.data.attempt
import app.mealie.client.data.copyText
import app.mealie.client.data.id
import app.mealie.client.data.label
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.timeOfDay
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TimePage
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import java.net.URLEncoder
import java.time.ZoneId
import kotlinx.coroutines.launch

/** The calendar feed: which meals it holds, when they are and what they are called. */
private class Feed(
    val meals: List<MealType>,
    /** The time of day, "18:30", for every meal that has one. The others last all day. */
    val times: Map<MealType, String>,
    val notes: Boolean,
    val minutes: String,
    val title: String,
) {
    val timed
        get() = meals.any { it in times }

    /** The link to subscribe to. It only names what differs from Mealie's defaults. */
    fun url(server: String, token: String) = buildString {
        append("$server/api/households/mealplans/ical/$token?lang=${Language.forServer()}")
        if (meals.size < MealType.entries.size) meals.forEach { append("&types=${it.key}") }
        if (!notes) append("&includeNotes=false")
        meals.forEach { meal -> times[meal]?.let { append("&${meal.key}=${encode(it)}") } }
        if (timed) {
            append("&tz=${encode(ZoneId.systemDefault().id)}")
            val duration = minutes.toIntOrNull()
            if (duration != null && duration in 1..1440 && duration != 60)
                append("&duration=$duration")
        }
        if (title.isNotBlank()) append("&summary=${encode(title.trim())}")
    }

    private val MealType.key
        get() = name.lowercase()

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
}

/** The meal plan as a subscription for any calendar app. */
@Composable
fun CalendarScreen() {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val canManage = user?.canManageHousehold == true
    val load = rememberLoad("ical") { one("households/mealplans/ical") }
    val chosen = remember {
        mutableStateMapOf<MealType, Boolean>().apply { MealType.entries.forEach { put(it, true) } }
    }
    val times = remember { mutableStateMapOf<MealType, String>() }
    var notes by rememberSaveable { mutableStateOf(true) }
    var minutes by rememberSaveable { mutableStateOf("60") }
    var title by rememberSaveable { mutableStateOf("") }
    val meals = MealType.entries.filter { chosen[it] == true }
    val feed = Feed(meals, times, notes, minutes, title)
    val token = load.value?.str("mealplanIcalToken").orEmpty()
    LoadPage(stringResource(R.string.ical_title), load) { _ ->
        if (token.isEmpty()) {
            item("off") { FeedOff(canManage) { load.reload() } }
            return@LoadPage
        }
        item("what") {
            MealsInFeed(meals) { meal ->
                // At least one meal has to stay.
                if (meal !in meals || meals.size > 1) chosen[meal] = meal !in meals
            }
            Group(Modifier.padding(top = 14.dp)) {
                SwitchRow(stringResource(R.string.ical_notes), notes) { notes = it }
            }
        }
        item("when") {
            Caption(stringResource(R.string.ical_times), Modifier.padding(top = 14.dp))
            Group {
                meals.forEachIndexed { i, meal ->
                    MealTime(meal, times[meal], divider = i < meals.lastIndex) {
                        if (it == null) times.remove(meal) else times[meal] = it
                    }
                }
            }
            Group(Modifier.padding(top = 14.dp)) {
                if (feed.timed)
                    TextRow(
                        stringResource(R.string.ical_duration),
                        minutes,
                        { minutes = it.filter(Char::isDigit).take(4) },
                        divider = true,
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                TextRow(
                    stringResource(R.string.ical_name),
                    title,
                    { title = it },
                    hint = "\${type}: \${title}",
                )
            }
            Hint(stringResource(R.string.ical_name_hint), Modifier.padding(top = 8.dp))
        }
        item("link") { Subscribe(feed.url(app.session.baseUrl.orEmpty().trimEnd('/'), token)) }
        if (canManage) item("manage") { ManageFeed { load.reload() } }
    }
}

@Composable
private fun FeedOff(canManage: Boolean, reload: () -> Unit) {
    val app = LocalApp.current
    Empty(
        Ic.CalendarPlus,
        stringResource(R.string.ical_off),
        if (canManage) stringResource(R.string.ical_off_text)
        else stringResource(R.string.ical_off_ask),
        action = if (canManage) stringResource(R.string.ical_turn_on) else null,
    ) {
        app.scope.launch {
            attempt { app.api.call("POST", "households/mealplans/ical") }
                .onSuccess { reload() }
                .onFailure(app.store::fail)
        }
    }
}

@Composable
private fun MealsInFeed(meals: List<MealType>, toggle: (MealType) -> Unit) {
    Caption(stringResource(R.string.ical_what))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MealType.entries.forEach { Chip(stringResource(it.label), it in meals) { toggle(it) } }
    }
}

/** When a [meal] is, or all day without a [time]. */
@Composable
private fun MealTime(meal: MealType, time: String?, divider: Boolean, onChange: (String?) -> Unit) {
    val tray = LocalTray.current
    val anchor = remember(meal) { Anchor() }
    val suggestion =
        when (meal) {
            MealType.Breakfast -> "08:00"
            MealType.Lunch -> "12:30"
            MealType.Dinner -> "18:30"
            else -> "15:00"
        }
    MenuRow(
        null,
        stringResource(meal.label),
        value = time?.let(::timeOfDay) ?: stringResource(R.string.ical_all_day),
        modifier = Modifier.anchor(anchor),
        divider = divider,
        chevron = true,
    ) {
        tray.open(anchor.rect) {
            TimePage(
                stringResource(meal.label),
                time ?: suggestion,
                stringResource(R.string.ical_all_day),
            ) {
                onChange(it)
                tray.close()
            }
        }
    }
}

@Composable
private fun Subscribe(url: String) {
    val app = LocalApp.current
    val context = LocalContext.current
    Column(Modifier.padding(top = 20.dp), Arrangement.spacedBy(10.dp)) {
        PillButton(
            stringResource(R.string.ical_subscribe),
            Modifier.fillMaxWidth(),
            Ic.CalendarPlus,
        ) {
            // Calendar apps recognise a subscription by this scheme.
            val feed = url.replaceFirst(Regex("^https?"), "webcal").toUri()
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, feed)) }
                .onFailure {
                    copyText(context, url)
                    app.store.say(R.string.ical_no_app)
                }
        }
        Group {
            MenuRow(Ic.Copy, stringResource(R.string.ical_copy), divider = true) {
                copyText(context, url)
                app.store.say(R.string.ical_copied)
            }
            MenuRow(Ic.Share, stringResource(R.string.ical_share)) { shareText(context, url) }
        }
        Hint(stringResource(R.string.ical_google))
    }
}

/** A new link makes the old one useless; turning the feed off removes it altogether. */
@Composable
private fun ManageFeed(reload: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val renew = remember { Anchor() }
    val turnOff = remember { Anchor() }
    Group(Modifier.padding(top = 20.dp)) {
        MenuRow(
            Ic.RotateCw,
            stringResource(R.string.ical_new_link),
            modifier = Modifier.anchor(renew),
            divider = true,
        ) {
            tray.confirm(
                renew.rect,
                txt(R.string.ical_new_link_title),
                txt(R.string.ical_new_link_text),
                txt(R.string.ical_new_link_action),
            ) {
                app.api.call("POST", "households/mealplans/ical")
                reload()
            }
        }
        MenuRow(
            Ic.Ban,
            stringResource(R.string.ical_turn_off),
            MaterialTheme.colorScheme.error,
            modifier = Modifier.anchor(turnOff),
        ) {
            tray.confirm(
                turnOff.rect,
                txt(R.string.ical_turn_off_title),
                txt(R.string.ical_turn_off_text),
                txt(R.string.ical_turn_off_action),
            ) {
                app.api.call("DELETE", "households/mealplans/ical")
                reload()
            }
        }
    }
}
