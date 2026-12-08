package utils.auto.collect

import utils.auto.getDepth
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CollectionsTest {
    @Test
    fun `classifies galleries using unique links`() {
        // Given 10 unique images and 20 duplicate non-image links
        val linksList = mutableListOf<URI>()
        repeat(10) { linksList.add(URI("https://example.com/image-$it.jpg")) }
        repeat(20) { linksList.add(URI("https://example.com/gallery")) }

        val links = LinkSet(linksList)

        // Then we have 11 unique links, mostly images
        assertEquals(11, links.size)
        assertTrue(links.areMostlyImages())
        assertEquals(10, links.numImages)
    }

    @Test
    fun `Case of 0 or 1 link`() {
        // Given 0 links
        val linksList = mutableListOf<URI>()
        val links = LinkSet(linksList)

        // Then not mostly images
        assertFalse(links.areMostlyImages())

        // Given 1 link that is an image
        val linksList2 = mutableListOf(URI("https://example.com/image.jpg"))
        val links2 = LinkSet(linksList2)
        assertTrue(links2.areMostlyImages())
    }

    @Test
    fun `Correctly gets most frequent depth across unique links`() {
        val linksList = mutableListOf(
            URI("https://example.com/a"),
            URI("https://example.com/b"),
            URI("https://example.com/a/one"),
            URI("https://example.com/b/two"),
            URI("https://example.com/c/three"),
        )
        repeat(20) { linksList.add(URI("https://example.com/a")) }

        assertEquals(2, LinkSet(linksList).getMostFrequentDepth())
        // Let's also make sure that we are measuring depth correctly
        assertEquals(2, getDepth(URI("https://example.com/a/one")))
    }
}
