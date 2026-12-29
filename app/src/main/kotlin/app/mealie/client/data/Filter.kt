package app.mealie.client.data

import androidx.annotation.StringRes
import app.mealie.client.R
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject

/** What cookbooks and meal plan rules can choose recipes by. */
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

    /**
     * The same comparison with room for the value. [Kind.Ago] counts days and has its own forms.
     */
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

/** One condition. Fields the app does not know are kept as they are. */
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
    internal val operators =
        setOf(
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
        // If deleting left a parenthesis without its partner, all of them go; Mealie would reject
        // the filter otherwise.
        val even = l.sumOf { it.left.length } == l.sumOf { it.right.length }
        return l.mapIndexed { i, r ->
                (if (i == 0) "" else if (r.or) " OR " else " AND ") +
                    (if (even) r else r.copy(left = "", right = ""))
            }
            .joinToString("")
    }

    /** Null if the text can't be split into single conditions. */
    fun parse(s: String): List<Rule>? = runCatching { RuleParser(s).rules() }.getOrNull()
}

/** Reads a filter in Mealie's notation. Throws if anything is not as expected. */
private class RuleParser(text: String) {
    private val tokens = tokenize(text)
    private var next = 0

    fun rules(): List<Rule> = buildList {
        while (next < tokens.size) add(rule(or = isNotEmpty() && joinedByOr()))
    }

    private fun joinedByOr() =
        when (tokens[next++].uppercase()) {
            "OR" -> true
            "AND" -> false
            else -> error("AND or OR expected")
        }

    private fun rule(or: Boolean): Rule {
        val left = parentheses("(")
        val attr = tokens[next++]
        val op = operator()
        val value = tokens[next++]
        val right = parentheses(")")
        return if (value.startsWith("["))
            Rule(attr, op, entries(value), list = true, or, left, right, quoted = '"' in value)
        else {
            val values = if (value.uppercase() == "NULL") emptyList() else listOf(value.trim('"'))
            Rule(attr, op, values, list = false, or, left, right, quoted = value.startsWith("\""))
        }
    }

    private fun parentheses(which: String): String {
        val start = next
        while (tokens.getOrNull(next) == which) next++
        return which.repeat(next - start)
    }

    /** One word or two, such as NOT IN. */
    private fun operator(): String {
        val one = tokens[next].uppercase()
        val two = "$one ${tokens.getOrNull(next + 1).orEmpty().uppercase()}"
        val op = if (two in Rules.operators) two else one
        require(op in Rules.operators)
        next += if (op == two) 2 else 1
        return op
    }

    private fun entries(list: String) =
        Regex(""""([^"]*)"|([^,\s][^,]*)""")
            .findAll(list.drop(1).dropLast(1))
            .map { m -> m.groupValues[1].ifEmpty { m.groupValues[2].trim() } }
            .toList()

    /** Words, single parentheses, quoted texts and whole lists in brackets. */
    private fun tokenize(s: String): List<String> = buildList {
        var i = 0
        while (i < s.length) {
            if (s[i] in " \n\t") {
                i++
                continue
            }
            val end =
                when (s[i]) {
                    '(',
                    ')' -> i + 1
                    '"' -> closing(s, '"', i) + 1
                    '[' -> closing(s, ']', i) + 1
                    else -> (i + 1..<s.length).firstOrNull { s[it] in " \n\t()\"[" } ?: s.length
                }
            add(s.substring(i, end))
            i = end
        }
    }

    private fun closing(s: String, mark: Char, from: Int) =
        s.indexOf(mark, from + 1).also { require(it > 0) }
}

/**
 * All rules that apply to this meal on this day, joined into one filter. Without [day] it is about
 * the whole week.
 */
fun ruleFilter(rules: List<JsonObject>, day: LocalDate?, type: MealType): String? =
    rules
        .filter { it.covers("day", day?.dayOfWeek?.name) && it.covers("entryType", type.name) }
        .map { it.str("queryFilterString") }
        .filter { it.isNotBlank() }
        .joinToString(" AND ") { "($it)" }
        .ifEmpty { null }

private fun JsonObject.covers(key: String, wanted: String?): Boolean {
    val value = str(key)
    return value.isEmpty() || value == "unset" || value.equals(wanted, ignoreCase = true)
}
