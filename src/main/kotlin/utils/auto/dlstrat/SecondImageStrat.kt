package utils.auto.dlstrat

import com.google.common.flogger.FluentLogger
import main.Downloader
import main.InternetEater
import utils.HtmlUtils
import utils.ResourceOpener
import utils.StringUtils
import utils.auto.Solution
import java.io.IOException

/** A strategy to download the second image on the page linked from a thumb, no matter what.  */
class SecondImageStrat private constructor(private val downloader: Downloader, private val origUrl: String?) :
    Solution.DownloadStrategy {

    @Throws(IOException::class)
    override fun downloadAll(thumbLinks: MutableList<String>) {
        for (thumbLink in thumbLinks) {
            getSecondImage(downloader, origUrl, thumbLink)
        }
    }

    companion object {
        private val log: FluentLogger = FluentLogger.forEnclosingClass()

        /** One way to get an image from a thumb link is to just dl the second one.  */ // make void version and share
        @Throws(IOException::class)
        fun getSecondImage(
            downloader: Downloader, origUrl: String?,
            page: String
        ): SecondImageStrat? {
            log.atInfo().log("Looking through page...")
            if (InternetEater.downloadIndexHtml) {
                downloader.getIt(page)
            }

            val tag: String
            ResourceOpener.getReaderForLink(page).use { hr ->
                hr.getNextImgTag() // get first
                tag = hr.getNextImgTag() // second
            }

            if (tag.isNotEmpty()) {
                val link: String? = HtmlUtils.grabAttribute(tag, "src")
                // Make absolute
                val absLink: String? = StringUtils.absolutify(link!!, origUrl!!)
                downloader.getIt(absLink)
                // done after second
                return SecondImageStrat(downloader, origUrl)
            }
            return null
        }
    }
}
