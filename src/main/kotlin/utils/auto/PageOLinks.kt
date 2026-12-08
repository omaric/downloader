package utils.auto

import utils.auto.collect.LinkSet
import utils.isImage
import java.net.URI

/**
 * Ordered list of getLinks and operations on them.
 */
class PageOLinks(links: MutableList<URI>) {
    private val set: LinkSet = LinkSet(links)

    /** Returns true if links are mostly images. Was used, now unused. */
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

    fun getLinks(): MutableList<String> = set.getLinks()

    /**
     * Finds the average depth of links and remove any that don't fit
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
