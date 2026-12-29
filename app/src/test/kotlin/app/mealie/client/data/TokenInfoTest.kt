package app.mealie.client.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TokenInfoTest {
    private fun jwt(claims: String) =
        "header.${Base64.getUrlEncoder().withoutPadding().encodeToString(claims.toByteArray())}.sig"

    /** A token taken for a short-lived one would be replaced again at every start. */
    @Test
    fun `tells device tokens from short-lived ones`() {
        assertEquals(
            TokenInfo(1900000000, device = true),
            TokenInfo.read(jwt("""{"long_token": true, "id": "ü?>", "exp": 1900000000}""")),
        )
        assertEquals(
            TokenInfo(1800000000, device = false),
            TokenInfo.read(jwt("""{"sub": "1", "exp": 1800000000}""")),
        )
    }

    @Test
    fun `leaves alone what it does not understand`() {
        assertNull(TokenInfo.read("not-a-jwt"))
        assertNull(TokenInfo.read(jwt("""{"sub": "1"}""")))
    }
}
