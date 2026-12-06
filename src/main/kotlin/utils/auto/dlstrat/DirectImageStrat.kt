package utils.auto.dlstrat

import com.google.common.flogger.FluentLogger
import main.Downloader
import utils.auto.absolutify
import utils.auto.Solution
import utils.isImage
import java.io.IOException
import java.net.URI

/** In this case, the links are just plain thumbnails and link directly to the image.  */
class DirectImageStrat private constructor(d: Downloader, private val origUrl: String?) :
    Solution.DownloadStrategy {
    private val downloader: Downloader = d

    @Throws(IOException::class)
    override fun downloadAll(thumbLinks: MutableList<String>) {
        downloader.getIt(thumbLinks)
    }

    companion object {
        private val log: FluentLogger = FluentLogger.forEnclosingClass()

        /**
         * If the page is actually an image, we're good.
         */
        @Throws(IOException::class)
        fun tryDirectImageStrat(
            downloader: Downloader,
            origUrl: String?,
            page: String,
        ): DirectImageStrat? {
            log.atInfo().log("Checking page...")
            if (!isImage(URI.create(page))) {
                return null
            }

            // Download it
            val absImage: String = absolutify(page, origUrl!!)
            downloader.getIt(absImage)

            return DirectImageStrat(downloader, origUrl)
        }
    }
}
