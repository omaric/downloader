package utils.auto.nextpagestrat

import utils.ResourceOpener
import utils.auto.Solution
import java.io.IOException

class ArrowNextPageStrat(
    // Saves time by saving the initial next page
    private var cachedNextPageUrl: String?,
) : Solution.NextPageStrategy {
    @Throws(IOException::class)
    override fun getNextPageUrl(url: String): String? {
        if (cachedNextPageUrl != null) {
            val temp = cachedNextPageUrl!!
            this.cachedNextPageUrl = null
            return temp
        } else {
            return getNextArrowLink(url)
        }
    }

    companion object {
        /** Return strat or null.  */
        @Throws(IOException::class)
        fun tryArrowNextPageStrat(url: String): ArrowNextPageStrat? {
            val nextPage: String? = getNextArrowLink(url)
            return if (nextPage == null) {
                null
            } else {
                ArrowNextPageStrat(nextPage)
            }
        }

        @Throws(IOException::class)
        private fun getNextArrowLink(url: String): String? {
            ResourceOpener.getReaderForLink(url).use { reader ->
                return reader.getNextArrowLink()
            }
        }
    }
}
