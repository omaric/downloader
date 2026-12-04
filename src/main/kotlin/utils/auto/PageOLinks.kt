package utils.auto

import utils.StringUtils
import utils.auto.collect.CountablePathSet
import java.net.URI

/**
 * Ordered list of getLinks and operations on them.
 */
class PageOLinks(links: MutableList<URI>) {
    private val set: CountablePathSet = CountablePathSet(links)

    // see if majority of them are images or paths
    private val isMostlyImages: Boolean = set.areMostlyImages()

    private val hasMultipleImages: Boolean = set.hasMultipleImages()

    /** Returns true if links are mostly images. Set upon initialization and never updated.  */
    fun areMostlyImages(): Boolean {
        return isMostlyImages
    }

    /**  Has over the minimum num images. */
    fun hasMultipleImages(): Boolean {
        return hasMultipleImages
    }

    fun removeNonImages() {
        val toRemove: MutableSet<URI?> = HashSet()
        for (uri in set) {
            if (uri != null && !StringUtils.isImage(uri)) {
                toRemove.add(uri)
            }
        }
        set.removeAll(toRemove)
    }

    /** Removes images.  */
    fun removeImages() {
        val toRemove: MutableSet<URI?> = HashSet()
        for (uri in set) {
            if (uri != null && StringUtils.isImage(uri)) {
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
        val averageDepth: Int = set.getAverageDepth()
        val toRemove: MutableSet<URI?> = HashSet()
        for (uri in set) {
            if (uri != null && StringUtils.getDepth(uri) != averageDepth) {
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
