package app.mealie.client.data

import androidx.annotation.StringRes
import app.mealie.client.R
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject

/** Womit Kochbücher und Würfelregeln Rezepte auswählen können. */
enum class RuleField(
    val key: String,
    @param:StringRes val label: Int,
    val kind: Kind,
    val source: String = "",
) {
    Category(
        "recipe_category.id",
        R.string.filter_field_category,
        Kind.Pick,
        "organizers/categories",
    ),
    Tag("tags.id", R.string.filter_field_tag, Kind.Pick, "organizers/tags"),
    Food("recipe_ingredient.food.id", R.string.filter_field_food, Kind.Pick, "foods"),
    FoodLabel(
        "recipe_ingredient.food.label_id",
        R.string.filter_field_food_label,
        Kind.Pick,
        "groups/labels",
    ),
    Tool("tools.id", R.string.filter_field_tool, Kind.Pick, "organizers/tools"),
    Household("household_id", R.string.filter_field_household, Kind.Pick, "groups/households"),
    Owner("user_id", R.string.filter_field_owner, Kind.Pick, "groups/members"),
    Favorite("favorited_by.id", R.string.filter_field_favorite, Kind.Pick, "groups/members"),
    Rating("rating", R.string.filter_field_rating, Kind.Number),
    Time("total_time_seconds", R.string.filter_field_time, Kind.Duration),
    LastMade("last_made", R.string.filter_field_last_made, Kind.Ago),
    Created("created_at", R.string.filter_field_created, Kind.Date),
    Updated("updated_at", R.string.filter_field_updated, Kind.Date);

    enum class Kind(val ops: List<String>) {
        Pick(listOf("IN", "NOT IN", "CONTAINS ALL")),
        Number(listOf(">=", "<=", "=", "<>", ">", "<", "IS", "IS NOT")),
        Duration(listOf("<=", ">=", "<", ">", "IS", "IS NOT")),
        Ago(listOf("<=", ">=", "IS", "IS NOT")),
        Date(listOf(">=", "<=", "=", "<>", ">", "<")),
    }

    @StringRes
    fun op(o: String): Int =
        when (kind) {
            Kind.Pick ->
                when (o) {
                    "IN" -> R.string.filter_op_any_of
                    "NOT IN" -> R.string.filter_op_none_of
                    else -> R.string.filter_op_all_of
                }
            Kind.Ago ->
                when (o) {
                    "<=" -> R.string.filter_op_longer_ago
                    ">=" -> R.string.filter_op_in_last
                    "IS" -> R.string.filter_op_never
                    else -> R.string.filter_op_ever
                }
            Kind.Date ->
                when (o) {
                    ">=" -> R.string.filter_op_from
                    "<=" -> R.string.filter_op_until
                    "=" -> R.string.filter_op_on
                    "<>" -> R.string.filter_op_not_on
                    ">" -> R.string.filter_op_after
                    else -> R.string.filter_op_before
                }
            else ->
                when (o) {
                    ">=" -> R.string.filter_op_at_least
                    "<=" -> R.string.filter_op_at_most
                    "=" -> R.string.filter_op_exactly
                    "<>" -> R.string.filter_op_not
                    ">" -> R.string.filter_op_more
                    "<" -> R.string.filter_op_less
                    "IS" -> R.string.filter_op_unset
                    else -> R.string.filter_op_set
                }
        }

    /** Derselbe Vergleich mit Platz für den Wert. [Kind.Ago] zählt Tage und hat eigene Formen. */
    @StringRes
    fun line(o: String): Int =
        when (kind) {
            Kind.Pick ->
                when (o) {
                    "IN" -> R.string.filter_line_any_of
                    "NOT IN" -> R.string.filter_line_none_of
                    else -> R.string.filter_line_all_of
                }
            Kind.Date ->
                when (o) {
                    ">=" -> R.string.filter_line_from
                    "<=" -> R.string.filter_line_until
                    "=" -> R.string.filter_line_on
                    "<>" -> R.string.filter_line_not_on
                    ">" -> R.string.filter_line_after
                    else -> R.string.filter_line_before
                }
            else ->
                when (o) {
                    ">=" -> R.string.filter_line_at_least
                    "<=" -> R.string.filter_line_at_most
                    "=" -> R.string.filter_line_exactly
                    "<>" -> R.string.filter_line_not
                    ">" -> R.string.filter_line_more
                    else -> R.string.filter_line_less
                }
        }
}

/** Eine Bedingung. Felder@, die die App nicht kennt, bleiben unverändert erhalten. */
data class Rule(
    val attr: String,
    val op: String,
    val values: List<String>,
    val list: Boolean,
    val or: Boolean = false,
    val left: String = "",
    val right: String = "",
    val quoted: Boolean = true,
) {
    val field
        get() = RuleField.entries.firstOrNull { it.key == attr }

    val empty
        get() = op == "IS" || op == "IS NOT"

    private fun value() =
        when {
            empty -> "NULL"
            list -> values.joinToString(",", "[", "]") { if (quoted) "\"$it\"" else it }
            quoted -> "\"${values.firstOrNull().orEmpty()}\""
            else -> values.firstOrNull().orEmpty()
        }

    override fun toString() = "$left$attr $op ${value()}$right"
}

object Rules {
    private val ops =
        listOf(
            "IS NOT",
            "NOT IN",
            "CONTAINS ALL",
            "NOT LIKE",
            "IS",
            "IN",
            "LIKE",
            ">=",
            "<=",
            "<>",
            "=",
            ">",
            "<",
        )

    fun text(l: List<Rule>): String {
        // Fehlt nach dem Löschen eine Klammer, fallen alle weg; sonst lehnt Mealie den Filter ab.
        val even = l.sumOf { it.left.length } == l.sumOf { it.right.length }
        return l.mapIndexed { i, r ->
                (if (i == 0) "" else if (r.or) " OR " else " AND ") +
                    (if (even) r else r.copy(left = "", right = ""))
            }
            .joinToString("")
    }

    /** null, wenn sich der Text nicht in einzelne Bedingungen zerlegen lässt. */
    fun parse(s: String): List<Rule>? = runCatching {
        val t = tokens(s)
        val out = mutableListOf<Rule>()
        var i = 0
        while (i < t.size) {
            var or = false
            if (out.isNotEmpty()) {
                or =
                    when (t[i].uppercase()) {
                        "OR" -> true
                        "AND" -> false
                        else -> error("Verknüpfung fehlt")
                    }
                i++
            }
            var left = ""
            while (t[i] == "(") {
                left += "("
                i++
            }
            val attr = t[i++]
            val two = "${t[i]} ${t.getOrNull(i + 1).orEmpty()}".uppercase()
            val op = ops.firstOrNull { it == two } ?: ops.first { it == t[i].uppercase() }
            i += if (' ' in op) 2 else 1
            val v = t[i++]
            var right = ""
            while (t.getOrNull(i) == ")") {
                right += ")"
                i++
            }
            out +=
                if (v.startsWith("["))
                    Rule(
                        attr,
                        op,
                        Regex(""""([^"]*)"|([^,\s][^,]*)""")
                            .findAll(v.drop(1).dropLast(1))
                            .map { m -> m.groupValues[1].ifEmpty { m.groupValues[2].trim() } }
                            .toList(),
                        true,
                        or,
                        left,
                        right,
                        '"' in v,
                    )
                else
                    Rule(
                        attr,
                        op,
                        if (v.uppercase() == "NULL") emptyList() else listOf(v.trim('"')),
                        false,
                        or,
                        left,
                        right,
                        v.startsWith("\""),
                    )
        }
        out
    }
        .getOrNull()

    private fun tokens(s: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < s.length) when (val ch = s[i]) {
            ' ',
            '\n',
            '\t' -> i++
            '(',
            ')' -> {
                out += ch.toString()
                i++
            }
            '"' -> {
                val e = s.indexOf('"', i + 1).also { require(it > 0) }
                out += s.substring(i, e + 1)
                i = e + 1
            }
            '[' -> {
                val e = s.indexOf(']', i).also { require(it > 0) }
                out += s.substring(i, e + 1)
                i = e + 1
            }
            else -> {
                var e = i
                while (e < s.length && s[e] !in " \n\t()\"[") e++
                out += s.substring(i, e)
                i = e
            }
        }
        return out
    }
}

/**
 * Alle Regeln, die an diesem Tag für diese Mahlzeit gelten, zu einem Filter verbunden. Ohne [day]
 * geht es um die ganze Woche.
 */
fun ruleFilter(rules: List<JsonObject>, day: LocalDate?, type: MealType): String? =
    rules
        .filter { r ->
            val d = r.str("day")
            val t = r.str("entryType")
            (d.isEmpty() || d == "unset" || day != null && d.equals(day.dayOfWeek.name, true)) &&
                (t.isEmpty() || t == "unset" || t.equals(type.name, true))
        }
        .map { it.str("queryFilterString") }
        .filter { it.isNotBlank() }
        .joinToString(" AND ") { "($it)" }
        .ifEmpty { null }
