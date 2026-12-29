package app.mealie.client.data

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class JsonTest {
    private fun read(text: String) = MealieJson.parseToJsonElement(text) as JsonObject

    @Test
    fun `missing, empty and mistyped fields read as empty`() {
        val o = read("""{"a": null, "b": {"c": 1}, "d": "x", "e": " "}""")
        assertEquals("", o.str("a"))
        assertEquals("", o.str("b"))
        assertEquals("", o.str("missing"))
        assertNull(o.strOrNull("e"))
        assertFalse(o.flag("d"))
        assertEquals(0.0, o.number("d"), 0.0)
        assertNull(o.obj("a"))
        assertEquals(emptyList<Any>(), o.list("b"))
        assertEquals(emptyList<Any>(), o.strings("d"))
    }

    @Test
    fun `writes nested values and keeps null as null`() {
        assertEquals(
            """{"n":1,"s":"a \"b\"","none":null,"l":["x",2.5],"o":{"on":true}}""",
            json(
                    "n" to 1,
                    "s" to "a \"b\"",
                    "none" to null,
                    "l" to listOf("x", 2.5),
                    "o" to mapOf("on" to true),
                )
                .toString(),
        )
    }

    /** Saving sends the whole object back; a lost field would be deleted on the server. */
    @Test
    fun `changing a field keeps those the app does not know`() {
        val o = read("""{"id":"7","name":"old","extras":{"k":"v"},"future":[1]}""")
        assertEquals(
            """{"id":"7","name":"new","extras":{"k":"v"},"future":[1]}""",
            o.with("name" to "new").toString(),
        )
        assertEquals(JsonNull, o.with("name" to null)["name"])
    }
}
