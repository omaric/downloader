package utils.auto.collect

import utils.auto.getDepth
import utils.isImage
import java.net.URI

/**
 * CountableElementSet (uniques) for URIs.
 * TODO tests
 */
class CountablePathSet(links: MutableList<URI>) : CountableElementSet<URI>(links) {
    /**
     * Path is either going to be images or HTML pages.
     */
    var numImages: Int? = null

    /** Returns true if mostly images. Counts images for the first time. */
    fun areMostlyImages(): Boolean {
        require(numImages == null)
        var localNumImages = 0
        for (link in this) {
            if (link!!.isImage()) {
                localNumImages += this.getOccurrences(link)
            }
        }
        val totalLinks: Int = this.size // Ignore dupes and just use size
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

    fun hasMultipleImages(): Boolean {
        require(numImages != null)
        return numImages!! >= MINIMUM_IMAGES
    }

    fun getAverageDepth(): Int {
        val depths: CountableElementSet<Int?> = CountableElementSet()
        for (uri in this) {
            depths.add(getDepth(uri!!))
        }
        val i: Int? = depths.getMostFrequent()
        checkNotNull(i) { "Paths were empty" }
        return i
    }


    fun getPaths(): MutableList<String> {
        val list: MutableList<String> = ArrayList()
        for (uri in this) {
            list.add(uri.toString())
        }
        return list
    }

    fun foreach(): Any? {
        return null
    }

    companion object {
        private const val MINIMUM_IMAGES = 10
    }
}
