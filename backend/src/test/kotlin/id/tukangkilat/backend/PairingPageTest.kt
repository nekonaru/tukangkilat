package id.tukangkilat.backend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PairingPageTest {

    @Test
    fun `requested url overrides the host header`() {
        assertEquals(
            "http://192.168.1.5:8080",
            PairingPage.resolveUrl("localhost:8080", 8080, "http://192.168.1.5:8080/")
        )
    }

    @Test
    fun `tunnel host becomes https without the local port`() {
        assertEquals(
            "https://abc-def.trycloudflare.com",
            PairingPage.resolveUrl("abc-def.trycloudflare.com", 8080, null)
        )
    }

    @Test
    fun `lan ip keeps its port`() {
        assertEquals(
            "http://192.168.1.150:8080",
            PairingPage.resolveUrl("192.168.1.150:8080", 8080, null)
        )
    }

    @Test
    fun `deep link carries the encoded server url`() {
        val link = PairingPage.deepLink("http://192.168.1.150:8080")
        assertTrue(link.startsWith("tukangkilat://server?url="))
        assertTrue(link.contains("192.168.1.150"))
    }

    @Test
    fun `qr svg and html render without awt`() {
        val svg = PairingPage.qrSvg(PairingPage.deepLink("http://192.168.1.150:8080"))
        assertTrue(svg.startsWith("<svg"))
        assertTrue(svg.contains("<path"))
        val html = PairingPage.html("http://192.168.1.150:8080")
        assertTrue(html.contains("http://192.168.1.150:8080"))
        assertTrue(html.contains("<svg"))
    }
}
