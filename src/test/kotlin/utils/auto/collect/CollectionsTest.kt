package utils.auto.collect

import utils.auto.getDepth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CollectionsTest {
    @Test
    fun `classifies galleries using unique links`() {
        // Given 10 unique images and 20 duplicate non-image links
        val linksList = mutableListOf<String>()
        repeat(10) { linksList.add("https://example.com/image-$it.jpg") }
        repeat(20) { linksList.add("https://example.com/gallery") }

        val links = LinkSet(linksList)

        // Then we have 11 unique links, mostly images
        assertEquals(11, links.size)
        assertTrue(links.areMostlyImages())
        assertEquals(10, links.numImages)
    }

    @Test
    fun `Case of 0 or 1 link`() {
        // Given 0 links
        val linksList = mutableListOf<String>()
        val links = LinkSet(linksList)

        // Then not mostly images
        assertFalse(links.areMostlyImages())

        // Given 1 link that is an image
        val linksList2 = mutableListOf("https://example.com/image.jpg")
        val links2 = LinkSet(linksList2)
        assertTrue(links2.areMostlyImages())
    }

    @Test
    fun `Correctly gets most frequent depth across unique links`() {
        val linksList = mutableListOf(
            "https://example.com/a",
            "https://example.com/b",
            "https://example.com/a/one",
            "https://example.com/b/two",
            "https://example.com/c/three",
        )
        repeat(20) { linksList.add("https://example.com/a") }

        assertEquals(2, LinkSet(linksList).getMostFrequentDepth())
        // Let's also make sure that we are measuring depth correctly
        assertEquals(2, getDepth("https://example.com/a/one"))
    }
}
