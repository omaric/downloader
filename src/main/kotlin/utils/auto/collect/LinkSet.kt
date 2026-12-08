package utils.auto.collect

import utils.auto.getDepth
import utils.isImage
import java.net.URI

/**
 * Unique links with helpers for classifying image galleries. Discards duplicate links by using Set.
 */
class LinkSet(links: MutableList<URI>) : HashSet<URI>(links) {
    /** Number of links that are to images, as opposed to HTML pages. */
    internal val numImages: Int = getNumImages()

    private fun getNumImages(): Int {
        var count = 0
        for (link in this) {
            if (link.isImage()) {
                count++
            }
        }
        return count
    }

    /**
     * Returns true if most links are images. Counts images for the first time and overwrites if
     *  called again.
     */
    fun areMostlyImages(): Boolean {
        // First, handle case of 0-1 links
        if (this.isEmpty()) {
            return false
        }
        if (this.size == 1) {
            return numImages == 1
        }
        return numImages >= (this.size / 2)
    }

    /** Returns true if there are at least MINIMUM_IMAGES images vs pages. */
    fun hasMoreThanThisNumOfImages(minimum: Int): Boolean {
        return numImages >= minimum
    }

    /**
     * Finds the most frequent depth of links. Returns -1 if no links.
     */
    fun getMostFrequentDepth(): Int {
        // Get a map of depths to counts of that depth
        val depthCounts = this
            .map { getDepth(it) }
            .groupingBy { it }
            .eachCount()
        // maxByOrNull returns the maximum value in the map and our key is the depth
        return depthCounts.maxByOrNull { it.value }?.key ?: -1
    }


    // TODO: Don't convert to String!
    fun getLinks(): MutableList<String> {
        val list: MutableList<String> = ArrayList()
        for (uri in this) {
            list.add(uri.toString())
        }
        return list
    }
}
