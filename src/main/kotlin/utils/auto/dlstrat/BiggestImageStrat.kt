package utils.auto.dlstrat

import com.google.common.flogger.FluentLogger
import main.Downloader
import main.InternetEater
import utils.ResourceOpener
import utils.StringUtils.Companion.absolutify
import utils.auto.Solution
import java.io.IOException

class BiggestImageStrat private constructor(
    private val downloader: Downloader,
    private val origUrl: String?,
) : Solution.DownloadStrategy {

    @Throws(IOException::class)
    override fun downloadAll(thumbLinks: MutableList<String>) {
        for (page in thumbLinks) {
            if (!downloadImageBySizeMethod(page)) {
                // didn't work for all thumbLinks; exit
                break
            }
        }
    }

    /** Supplies all our arguments to our static method.  */
    @Throws(IOException::class)
    private fun downloadImageBySizeMethod(page: String): Boolean {
        return downloadImageBySize(
            downloader,
            origUrl,
            page,
            false
        ) != ImageUriAndSize.EMPTY
    }

    /**
     * Immutable info class storing image uri and size in bytes
     */
    private class ImageUriAndSize(
        val uri: String? = null,
        val imageSize: Long = -1,
    ) {

        companion object {
            val EMPTY = ImageUriAndSize()
        }
    }

    companion object {
        private val log: FluentLogger = FluentLogger.forEnclosingClass()
        private const val MIN_SIZE_IN_BYTES = 1024 * 10 // at least 10kB

        /**
         * Finds all images on the page and downloads the largest one. If a biggest image couldn't be
         * found, returns empty object.
         */
        @Throws(IOException::class)
        private fun downloadImageBySize(
            downloader: Downloader, origUrl: String?, page: String, verboseLog: Boolean,
        ): ImageUriAndSize {
            if (verboseLog) {
                log.atInfo().log("Looking through page...")
            }
            // if index download
            if (InternetEater.downloadIndexHtml) {
                downloader.getIt(page)
            }

            // get all images on page
            val relImages = getImagesOnPage(page)
            // todo (nice) this should filter out redundant images, other servers, etc.
            val absImages = absolutify(relImages, origUrl!!)

            // Find largest image
            if (verboseLog) {
                log.atInfo().log("Getting sizes of all images on page...")
            }
            val biggestImage: ImageUriAndSize = getSizeOfBiggestImage(absImages)
            if (biggestImage.imageSize < MIN_SIZE_IN_BYTES) {
                return ImageUriAndSize.EMPTY // exit if one couldn't be found
            }

            // otherwise download
            downloader.getIt(biggestImage.uri)
            return biggestImage
            // Maybe we could fall back on pattern if no max image could be found.
        }

        /**
         * One way to get an image from a thumb link is to look for the biggest on the page and dl that.
         * This will build a strat for you after trying it on one page. Returns null if it didn't work.
         */
        @Throws(IOException::class)
        fun tryBiggestImageStrat(
            downloader: Downloader, origUrl: String?, page: String,
        ): BiggestImageStrat? {
            val biggestImage: ImageUriAndSize =
                downloadImageBySize(downloader, origUrl, page, true)
            if (biggestImage == ImageUriAndSize.EMPTY) {
                return null
            }

            return BiggestImageStrat(downloader, origUrl)
        }

        /** Returns the size of the biggest image on the page, or -1 if there was no clear winner.  */
        private fun getSizeOfBiggestImage(uris: MutableList<String>): ImageUriAndSize {
            val imagesAndSizes = getImageSizes(uris)
            val max: ImageUriAndSize? = imagesAndSizes.maxByOrNull { x -> x.imageSize }

            return max ?: ImageUriAndSize.EMPTY
        }

        /**
         * Gets a map of images to sizes. What do if size can't be found? For now we just add
         * those.
         */
        private fun getImageSizes(uris: MutableList<String>): List<ImageUriAndSize> {
            return uris.map { uri -> ImageUriAndSize(uri, getImageSize(uri)) }
        }

        /** Get the size of a image at a url from the header. Can be -1. Must be abs URI and image.  */
        private fun getImageSize(uri: String): Long {
            return try {
                ResourceOpener.getContentLength(uri)
            } catch (_: IOException) {
                -1
            }
        }
    }
}
