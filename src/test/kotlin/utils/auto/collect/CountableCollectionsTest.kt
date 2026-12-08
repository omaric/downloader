package utils.auto.collect

import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CountableCollectionsTest {
    @Test
    fun `classifies galleries using unique links`() {
        // Given 10 unique images and 20 duplicate non-image links
        val links = mutableListOf<URI>()
        repeat(10) { links.add(URI("https://example.com/image-$it.jpg")) }
        repeat(20) { links.add(URI("https://example.com/gallery")) }

        val paths = CountablePathSet(links)

        // Then we have 11 unique paths, mostly images
        assertEquals(11, paths.size)
        assertTrue(paths.areMostlyImages())
        assertEquals(10, paths.numImages)
    }

    @Test
    fun `Case of 0 or 1 path`() {
        // Given 0 paths
        val links = mutableListOf<URI>()
        val paths = CountablePathSet(links)

        // Then not mostly images
        assertFalse(paths.areMostlyImages())

        // Given 1 path that is an image
        val links2 = mutableListOf(URI("https://example.com/image.jpg"))
        val paths2 = CountablePathSet(links2)
        assertTrue(paths2.areMostlyImages())
    }

    @Test
    fun `Correctly gets most frequent depth across unique paths`() {
        val links = mutableListOf(
            URI("https://example.com/a"),
            URI("https://example.com/b"),
            URI("https://example.com/a/one"),
            URI("https://example.com/b/two"),
            URI("https://example.com/c/three"),
        )
        repeat(20) { links.add(URI("https://example.com/a")) }

        assertEquals(2, CountablePathSet(links).getMostFrequentDepth())
        //
    }
}
