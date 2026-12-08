package utils.auto

import utils.auto.collect.LinkSet
import utils.isImage

/**
 * Ordered list of getLinks and operations on them.
 */
class PageOLinks(links: MutableList<String>) {
    private val set: LinkSet = LinkSet(links)

    /** Returns true if links are mostly images. Was used, now unused. */
    val areMostlyImages: Boolean = set.areMostlyImages()

    /** Returns true if there are at least MINIMUM_IMAGES images vs pages. */
    fun hasLotsOfImages(minimum: Int): Boolean = set.hasMoreThanThisNumOfImages(minimum)

    fun removeNonImages() {
        val toRemove: MutableSet<String> = HashSet()
        for (link in set) {
            if (!link.isImage()) {
                toRemove.add(link)
            }
        }
        set.removeAll(toRemove)
    }

    /** Removes images.  */
    fun removeImages() {
        val toRemove: MutableSet<String> = HashSet()
        for (link in set) {
            if (link.isImage()) {
                toRemove.add(link)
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
        val toRemove: MutableSet<String> = HashSet()
        for (link in set) {
            if (getDepth(link) != mostFrequentDepth) {
                toRemove.add(link)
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
