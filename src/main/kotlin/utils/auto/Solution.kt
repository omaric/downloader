package utils.auto

import java.io.IOException
import java.net.URI

// TODO (nice to have): Use URI instead of String for URLs.
class Solution {
    var findImageStrategy: FindImageStrategy? = null
    var downloadStrategy: DownloadStrategy? = null
    var nextPageStrategy: NextPageStrategy? = null

    /** A strategy to find the relevant thumbs and distinguish them from non-thumbs on the page.  */
    interface FindImageStrategy {
        /** Returns the list of the relevant thumbs. Never returns null.  */
        fun getList(): MutableList<URI>
    }

    /** A strategy to find and download the relevant image on a page linked from a thumb.  */
    interface DownloadStrategy {
        /** Downloads the image at each of the given absolute thumbnail links, using this strat. */
        @Throws(IOException::class)
        fun downloadAll(thumbLinks: MutableList<String>)
    }

    interface NextPageStrategy {
        /** Gets the next arrow ('>') that is a hyperlink.  */
        @Throws(IOException::class)
        fun getNextPageUrl(url: String): String?
    }
}
