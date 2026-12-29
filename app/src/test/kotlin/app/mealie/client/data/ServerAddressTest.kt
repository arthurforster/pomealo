package app.mealie.client.data

import java.net.InetAddress
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerAddressTest {
    /** Decides where the sign-in token goes. */
    @Test
    fun `only the same scheme, host and port is the user's own server`() {
        val own = "https://mealie.example/kitchen"
        assertTrue("https://mealie.example/api/recipes".toHttpUrl().isOn(own))
        assertTrue("https://MEALIE.example:443/api".toHttpUrl().isOn(own))
        assertFalse("http://mealie.example/api".toHttpUrl().isOn(own))
        assertFalse("https://mealie.example:9000/api".toHttpUrl().isOn(own))
        assertFalse("https://mealie.example.evil.com/api".toHttpUrl().isOn(own))
        assertFalse("https://mealie.example@evil.com/api".toHttpUrl().isOn(own))
        assertFalse("https://mealie.example/api".toHttpUrl().isOn(null))
        assertFalse("https://mealie.example/api".toHttpUrl().isOn("mealie.example"))
    }

    @Test
    fun `finds the host in an address however it was typed`() {
        assertEquals("mealie.example", HomeNetwork.host(" mealie.example/kitchen "))
        assertEquals("192.168.0.5", HomeNetwork.host("http://192.168.0.5:9000"))
        assertEquals("nas.local", HomeNetwork.host("nas.local:9925"))
        assertEquals("fd00::1", HomeNetwork.host("http://[fd00::1]:9000"))
        assertNull(HomeNetwork.host("not an address"))
    }

    @Test
    fun `knows which addresses need the home network permission`() {
        fun local(address: String) = HomeNetwork.isLocal(InetAddress.getByName(address))
        for (a in
            listOf(
                "192.168.0.5",
                "10.1.2.3",
                "172.16.0.1",
                "169.254.1.1",
                "100.64.0.1",
            )) assertTrue(a, local(a))
        for (a in listOf("fd12::1", "fe80::1")) assertTrue(a, local(a))
        for (a in
            listOf(
                "127.0.0.1",
                "::1",
                "8.8.8.8",
                "172.32.0.1",
                "100.128.0.1",
                "2001:db8::1",
            )) assertFalse(a, local(a))
    }
}
