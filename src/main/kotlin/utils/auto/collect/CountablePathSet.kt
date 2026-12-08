package utils.auto.collect

import utils.auto.getDepth
import utils.isImage
import java.net.URI

/**
 * Unique paths with helpers for classifying image galleries. Ignores duplicate links by using set.
 */
class CountablePathSet(links: MutableList<URI>) : HashSet<URI>(links) {
    /**
     * Path is either going to be images or HTML pages.
     */
    var numImages: Int? = null

    /**
     * Returns true if most links are images. Counts images for the first time and overwrites if
     *  called again.
     */
    fun areMostlyImages(): Boolean {
        var localNumImages = 0
        for (link in this) {
            if (link.isImage()) {
                localNumImages++
            }
        }
        val totalLinks: Int = this.size
        numImages = localNumImages
        // Handle case of 0-1 links
        if (totalLinks == 0) {
            return false
        }
        if (totalLinks == 1) {
            return numImages == 1
        }
        return numImages!! >= (totalLinks / 2)
    }

    /** Returns true if there are at least MINIMUM_IMAGES images vs pages. */
    fun hasSufficientImages(): Boolean {
        require(numImages != null)
        // numImages is a var, so we need a null check again
        return numImages!! >= MINIMUM_IMAGES
    }

    /**
     * Finds the most frequent depth of paths. Returns -1 if no paths.
     */
    fun getMostFrequentDepth(): Int {
        // Get a map of depths to counts of that depth
        val depthCounts = this
            .map { getDepth(it) }
            .groupingBy { it }
            .eachCount()
        // maxByOrNull returns the maximum value in the map and our key is the depth
        return depthCounts.maxByOrNull { it.value }?.key
            ?: -1
    }


    // TODO: Don't convert to String!
    fun getPaths(): MutableList<String> {
        val list: MutableList<String> = ArrayList()
        for (uri in this) {
            list.add(uri.toString())
        }
        return list
    }

    companion object {
        /** The minimum number of images for calculating. */
        private const val MINIMUM_IMAGES = 10
    }
}
