package utils.auto.collect

import utils.StringUtils
import java.net.URI

/**
 * CountableElementSet (uniques) for URIs.
 * TODO tests
 */
class CountablePathSet(links: MutableList<URI>) : CountableElementSet<URI>(links) {
    /**
     * Path is either going to be images or HTML pages. We could cache this, but we don't use it
     * often.
     */
    fun areMostlyImages(): Boolean {
        var numImages = 0
        for (link in this) {
            if (StringUtils.isImage(link!!)) {
                numImages += this.getOccurrences(link)
            }
        }
        val totalLinks: Int = this.getTotalSum()
        return numImages >= (totalLinks / 2)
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
}
