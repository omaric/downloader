package utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import utils.auto.absolutify
import java.net.URI

class UtilsTest {
    @Test
    fun isImage() {
        assertTrue("https://example.com/image.png".isImage())
        assertTrue("https://example.com/image.jpeg".isImage())
        assertTrue("https://example.com/image.jpg".isImage())
        assertTrue("https://example.com/image.gif".isImage())
        assertTrue("https://example.com/image.webp".isImage())

        assertFalse("https://example.com/image.txt".isImage())
        assertFalse("https://example.com/image.pdf".isImage())
    }

    @Test
    fun `absolutifies URI without losing authority or escaped path`() {
        val result = absolutify(
            URI("../image%20one.jpg?size=large"),
            "https://example.com:8443/gallery/page.html",
            terminateSSL = false,
        )

        assertEquals("https://example.com:8443/image%20one.jpg?size=large", result)
    }

    @Test
    fun `absolutifies network path URI using base scheme`() {
        val result = absolutify(
            URI("//cdn.example.com/image.jpg"),
            "https://example.com/gallery",
            terminateSSL = false,
        )

        assertEquals("https://cdn.example.com/image.jpg", result)
    }

    @Test
    fun `converts resolved HTTPS URI to HTTP when requested`() {
        val result = absolutify(
            URI("/https-image.jpg?next=https://cdn.example.com/image.jpg"),
            "https://example.com:8443/https-gallery",
            terminateSSL = true,
        )

        assertEquals(
            "http://example.com:8443/https-image.jpg?next=https://cdn.example.com/image.jpg",
            result,
        )
    }
}