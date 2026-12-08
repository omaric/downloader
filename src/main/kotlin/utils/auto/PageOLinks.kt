package utils.auto

import utils.auto.collect.CountablePathSet
import utils.isImage
import java.net.URI

/**
 * Ordered list of getLinks and operations on them.
 */
class PageOLinks(links: MutableList<URI>) {
    private val set: CountablePathSet = CountablePathSet(links)

    /** Returns true if links are mostly images. */
    val areMostlyImages: Boolean = set.areMostlyImages()

    /** Returns true if there are at least MINIMUM_IMAGES images vs pages. */
    fun hasLotsOfImages(minimum: Int): Boolean = set.hasMoreThanThisNumOfImages(minimum)

    fun removeNonImages() {
        val toRemove: MutableSet<URI?> = HashSet()
        for (uri in set) {
            if (!uri.isImage()) {
                toRemove.add(uri)
            }
        }
        set.removeAll(toRemove)
    }

    /** Removes images.  */
    fun removeImages() {
        val toRemove: MutableSet<URI?> = HashSet()
        for (uri in set) {
            if (uri.isImage()) {
                toRemove.add(uri)
            }
        }
        set.removeAll(toRemove)
    }

    fun getLinks(): MutableList<String> = set.getPaths()

    /**
     * Finds the average depth of paths and remove any that don't fit
     */
    fun collapseDepth() {
        val mostFrequentDepth: Int = set.getMostFrequentDepth()
        if (mostFrequentDepth == -1) {
            return
        }
        val toRemove: MutableSet<URI?> = HashSet()
        for (uri in set) {
            if (getDepth(uri) != mostFrequentDepth) {
                toRemove.add(uri)
            }
        }
        set.removeAll(toRemove)
    }

    fun size(): Int {
        return set.size
    }

    fun isEmpty(): Boolean = set.isEmpty()

    companion object {
        val EMPTY: PageOLinks = PageOLinks(ArrayList())
    }
}
