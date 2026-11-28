package utils.auto

import java.io.IOException

class Solution {
    var findImageStrategy: FindImageStrategy? = null
    var downloadStrategy: DownloadStrategy? = null
    var nextPageStrategy: NextPageStrategy? = null

    /** A strategy to find the relevant thumbs and distinguish them from non-thumbs on the page.  */
    interface FindImageStrategy {
        fun getImages(): MutableList<String>
    }

    /** A strategy to find and download the relevant image on a page linked from a thumb.  */
    interface DownloadStrategy {
        /** Download the image at each of the given absolute thumbnail links, using this strategy.  */
        @Throws(IOException::class)
        fun downloadAll(thumbLinks: MutableList<String>)
    }

    interface NextPageStrategy {
        /** Gets the next arrow ('>') that is a hyperlink.  */
        @Throws(IOException::class)
        fun getNextPageUrl(url: String): String?
    }
}
