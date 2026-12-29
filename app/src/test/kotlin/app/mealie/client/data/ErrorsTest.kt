package app.mealie.client.data

import app.mealie.client.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorsTest {
    private fun text(code: Int, body: String) = ApiException.of(code, body).text

    @Test
    fun `passes on what Mealie says`() {
        assertEquals(plain("Name taken"), text(400, """{"detail": {"message": "Name taken"}}"""))
        assertEquals(plain("Name taken"), text(500, """{"detail": "Name taken"}"""))
        assertEquals(
            txt(R.string.error_link_expired),
            text(400, """{"detail": {"message": "Invalid token"}}"""),
        )
    }

    @Test
    fun `has a text of its own for everything else`() {
        assertEquals(txt(R.string.error_500, 502), text(502, "<html>Bad Gateway</html>"))
        assertEquals(txt(R.string.error_422), text(422, """{"detail": [{"loc": ["body"]}]}"""))
        assertEquals(txt(R.string.error_404), text(404, """{"detail": "Not Found"}"""))
        assertEquals(txt(R.string.error_code, 409), text(409, ""))
    }
}
