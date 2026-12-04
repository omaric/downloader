package utils.auto.collect

import utils.StringUtils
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
            if (StringUtils.isImage(link!!)) {
                localNumImages += this.getOccurrences(link)
            }
        }
        val totalLinks: Int = this.getTotalSum() // TODO: Try just using size.
        numImages = localNumImages
        return numImages!! >= (totalLinks / 2)
    }

    fun hasMultipleImages(): Boolean {
        require(numImages != null)
        return numImages!! >= MINIMUM_IMAGES
    }

    fun getAverageDepth(): Int {
        val depths: CountableElementSet<Int?> = CountableElementSet()
        for (uri in this) {
            depths.add(StringUtils.getDepth(uri!!))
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
