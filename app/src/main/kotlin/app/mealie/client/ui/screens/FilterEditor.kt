package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealie.client.data.ApiException
import app.mealie.client.data.Durations
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Rule
import app.mealie.client.data.RuleField
import app.mealie.client.data.RuleField.Kind
import app.mealie.client.data.Rules
import app.mealie.client.data.friendly
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.divider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Ein Filter in Bearbeitung: als einzelne Bedingungen oder, wenn es verzwickt wird, als Text. */
class FilterState(start: String) {
    val rules = mutableStateListOf<Rule>()
    var text by mutableStateOf(start)
    var raw by mutableStateOf(false)
    val value get() = if (raw) text.trim() else Rules.text(rules)
    init { val p = Rules.parse(start); if (p != null) rules += p else raw = start.isNotBlank() }
    fun asText() { text = Rules.text(rules); raw = true }
    /** Geht nur, wenn sich der Text zerlegen lässt. */
    fun asRules(): Boolean { val p = Rules.parse(text) ?: return false; rules.clear(); rules += p; raw = false; return true }
}

internal val JsonObject.title get() = str("fullName").ifBlank { name.ifBlank { str("username") } }
private val GermanDate = DateTimeFormatter.ofPattern("d.M.uuuu")

internal fun Rule.words(names: Map<String, String>): String {
    val f = field ?: return "$attr $op ${values.joinToString()}"
    if (empty) return f.op(op)
    val v = values.firstOrNull().orEmpty()
    return "${f.op(op)} " + when (f.kind) {
        Kind.Pick -> values.joinToString(", ") { names[it] ?: "…" }
        Kind.Number -> "$v ${if (v == "1") "Stern" else "Sterne"}"
        Kind.Duration -> Durations.label(v.toDoubleOrNull()?.toLong(), null) ?: v
        Kind.Ago -> Regex("""\d+""").find(v)?.value?.let { "$it Tage" + if (op == ">=") "n" else "" } ?: v
        Kind.Date -> runCatching { LocalDate.parse(v.take(10)).friendly() }.getOrDefault(v)
    }
}

/** Bedingungen für Rezepte, darunter live, wie viele gerade passen. */
@Composable
fun FilterEditor(s: FilterState) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val names = remember { mutableStateMapOf<String, String>() }
    var count by remember { mutableStateOf<Int?>(null) }
    var bad by remember { mutableStateOf(false) }
    val value = s.value
    LaunchedEffect(s.rules.mapNotNull { it.field?.source }.distinct().sorted().joinToString()) {
        s.rules.mapNotNull { it.field?.source }.filter { it.isNotEmpty() }.distinct().forEach { src -> runCatching { app.api.all(src) }.onSuccess { l -> l.forEach { names[it.id] = it.title } } }
    }
    LaunchedEffect(value) {
        delay(350)
        try { count = app.api.recipes(RecipeQuery(where = value.ifEmpty { null }), 1, 1).total; bad = false }
        catch (e: CancellationException) { throw e } catch (e: Exception) { count = null; bad = e is ApiException && e.code in 400..499 }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (s.raw) Field(s.text, { s.text = it }, "rating >= 4 AND …", singleLine = false, minLines = 3, maxLines = 10, keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false))
        else Group {
            s.rules.forEachIndexed { i, r ->
                val a = remember(i) { Anchor() }
                Row(Modifier.anchor(a).fillMaxWidth().divider(true, 0.dp, 0.dp).pressable(scale = 0.985f) { if (r.field != null) tray.open(a.rect) { RuleTray(r) { n -> s.rules[i] = n.copy(or = r.or, left = r.left, right = r.right) } } }.padding(vertical = 11.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    if (i > 0) Chip(if (r.or) "oder" else "und", false) { s.rules[i] = r.copy(or = !r.or) }
                    Column(Modifier.weight(1f)) {
                        Text(r.left + (r.field?.label ?: "Eigene Bedingung") + r.right, style = MaterialTheme.typography.titleMedium)
                        Text(r.words(names), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Icon(Ic.X, "Bedingung entfernen", pressIcon { s.rules.removeAt(i) }.size(18.dp), c.onSurfaceVariant)
                }
            }
            val a = remember { Anchor() }
            MenuRow(Ic.Plus, "Bedingung", c.primary, modifier = Modifier.anchor(a)) { tray.open(a.rect) { RuleTray(null) { s.rules += it } } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(
                when { bad -> "So versteht Mealie den Filter nicht."; count == null -> " "; value.isEmpty() -> "Ohne Bedingung passen alle $count Rezepte."; count == 1 -> "1 Rezept passt."; else -> "$count Rezepte passen." },
                Modifier.weight(1f), if (bad) c.error else c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            Text(if (s.raw) "Einzeln" else "Als Text", pressIcon { if (s.raw) { if (!s.asRules()) app.store.say("Der Text lässt sich nicht in Bedingungen zerlegen") } else s.asText() }.padding(vertical = 6.dp), c.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun RuleTray(start: Rule?, onDone: (Rule) -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var field by remember { mutableStateOf(start?.field) }
    TrayPages(field, { if (it == null) 0 else 1 }) { f ->
        if (f == null) Column(Modifier.padding(24.dp)) {
            TrayTitle("Bedingung")
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) { RuleField.entries.forEach { e -> MenuRow(null, e.label, chevron = true) { field = e } } }
        } else {
            val old = start?.takeIf { it.field == f }
            var op by remember(f) { mutableStateOf(old?.op?.takeIf { it in f.kind.ops } ?: f.kind.ops[0]) }
            val picked = remember(f) { mutableStateListOf<String>().apply { if (f.kind == Kind.Pick) addAll(old?.values.orEmpty()) } }
            var text by remember(f) {
                val v = old?.values?.firstOrNull().orEmpty()
                mutableStateOf(when (f.kind) {
                    Kind.Duration -> Durations.label(v.toDoubleOrNull()?.toLong(), null) ?: "30 Min"
                    Kind.Ago -> Regex("""\d+""").find(v)?.value ?: "30"
                    Kind.Date -> (runCatching { LocalDate.parse(v.take(10)) }.getOrNull() ?: LocalDate.now()).format(GermanDate)
                    Kind.Number -> v.ifEmpty { "4" }
                    Kind.Pick -> ""
                })
            }
            val none = op == "IS" || op == "IS NOT"
            val value: List<String>? = when {
                none -> emptyList()
                f.kind == Kind.Pick -> picked.toList().ifEmpty { null }
                f.kind == Kind.Number -> text.replace(',', '.').toDoubleOrNull()?.let { listOf(text.replace(',', '.')) }
                f.kind == Kind.Duration -> Durations.parse(text)?.let { listOf("$it") }
                f.kind == Kind.Ago -> text.trim().toIntOrNull()?.let { listOf("\$NOW-${it}d") }
                else -> runCatching { LocalDate.parse(text.trim(), GermanDate) }.getOrNull()?.let { listOf(it.toString()) }
            }
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
                if (start == null) BackTitle(f.label) { field = null } else TrayTitle(f.label)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { f.kind.ops.forEach { o -> Chip(f.op(o), o == op) { op = o } } }
                if (f.kind == Kind.Pick) PickMany(f, picked)
                else if (!none) {
                    Field(text, { text = it }, "", keyboard = KeyboardOptions(keyboardType = if (f.kind == Kind.Number || f.kind == Kind.Ago) KeyboardType.Decimal else KeyboardType.Text))
                    Hint(when (f.kind) { Kind.Number -> "Sterne von 0 bis 5"; Kind.Duration -> "Zum Beispiel 30 Min oder 1 Std 15 Min"; Kind.Ago -> "Anzahl der Tage"; else -> "Tag, Monat und Jahr, zum Beispiel 24.12.2026" })
                }
                PillButton("Übernehmen", Modifier.fillMaxWidth(), enabled = value != null) {
                    onDone(Rule(f.key, op, value!!, f.kind == Kind.Pick, quoted = f.kind == Kind.Pick || f.kind == Kind.Date)); tray.close()
                }
            }
        }
    }
}

@Composable
private fun PickMany(f: RuleField, picked: MutableList<String>) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    var all by remember(f) { mutableStateOf<List<JsonObject>?>(null) }
    var q by remember(f) { mutableStateOf("") }
    val first = remember(f) { picked.toSet() }
    LaunchedEffect(f) { runCatching { app.api.all(f.source) }.onSuccess { l -> all = l.sortedWith(compareBy({ it.id !in first }, { it.title.lowercase() })) }.onFailure { app.store.fail(it); all = emptyList() } }
    val l = all
    if (l == null) Box(Modifier.fillMaxWidth().padding(20.dp), Alignment.Center) { Spinner(Modifier.size(24.dp), c.primary) }
    else {
        if (l.size > 9) Field(q, { q = it }, "Suchen", icon = Ic.Search)
        LazyColumn(Modifier.heightIn(max = 300.dp)) { items(l.filter { q.isBlank() || it.title.contains(q.trim(), true) }, key = { it.id }) { o -> TickRow(o.title, o.id in picked) { if (!picked.remove(o.id)) picked += o.id } } }
        if (l.isEmpty()) Hint("Hier gibt es noch nichts zur Auswahl.")
    }
}
