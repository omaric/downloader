package utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HtmlUtilsTest {
    @Test
    fun `grabAttribute reads double and single quoted values`() {
        assertEquals("image.jpg", grabAttribute("<img src=\"image.jpg\">", "src"))
        assertEquals("large image.jpg", grabAttribute("<img alt='large image.jpg'>", "alt"))
    }

    @Test
    fun `grabAttribute handles equals in value and missing attribute`() {
        assertEquals("a=b", grabAttribute("<a href=\"a=b\">", "href"))
        assertNull(grabAttribute("<a href=\"page.html\">", "title"))
    }

    @Test
    fun `grabHrefFromLinkTag reads href from open and whole links`() {
        assertEquals("/page.html", grabHrefFromLinkTag("<a href=\"/page.html\">"))
        assertEquals("page.html", grabHrefFromLinkTag("<a href='page.html'>next</a>"))
        assertNull(grabHrefFromLinkTag("<a title=\"page\">"))
    }

    @Test
    fun `grabInnerHtmlFromWholeLink reads content and rejects incomplete links`() {
        assertEquals("Next page", grabInnerHtmlFromWholeLink("<a href=\"/next\">Next page</a>"))
        assertEquals("", grabInnerHtmlFromWholeLink("<a href=\"/next\"></a>"))
        assertNull(grabInnerHtmlFromWholeLink("not a link"))
        assertNull(grabInnerHtmlFromWholeLink("<a>unfinished"))
    }

    @Test
    fun `readTagTitle reads open close and attributed tag names`() {
        assertEquals("a", readTagTitle("<a>"))
        assertEquals("a", readTagTitle("<a href=\"/page\">"))
        assertEquals("a", readTagTitle("</a>"))
    }

    @Test
    fun `isCloseATag recognizes closing link tag case insensitively`() {
        assertTrue(isCloseATag("</a>"))
        assertTrue(isCloseATag("</A>"))
        assertFalse(isCloseATag("<a>"))
        assertFalse(isCloseATag("</div>"))
    }

    @Test
    fun `isImageDivTag requires a div with a url`() {
        assertTrue(isImageDivTag("<div style=\"background: url(image.jpg)\">"))
        assertFalse(isImageDivTag("<div>plain content</div>"))
        assertFalse(isImageDivTag("<span style=\"background: url(image.jpg)\">"))
    }
}
