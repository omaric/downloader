package utils

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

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
}