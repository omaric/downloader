package utils.auto.dlstrat

import com.google.common.flogger.FluentLogger
import main.Downloader
import main.InternetEater
import utils.ResourceOpener
import utils.auto.absolutify
import utils.auto.Solution
import utils.auto.getDepth
import utils.auto.getDomainFromHost
import java.io.IOException
import java.net.MalformedURLException
import java.net.URI
import java.net.URL
import java.util.regex.Pattern

/**
 * Use key (i.e. "pattern") to find biggest image instead of getting size every time. Faster than
 * the other one, but may be buggy.
 *
 * This is the main DownloadStrategy expected to work if not using DirectImageStrat.
 */
class BiggestImagePatternStrat private constructor(
    private val key: Key,
    private val downloader: Downloader,
    private val origUrl: String,
) : Solution.DownloadStrategy {

    @Throws(IOException::class)
    override fun downloadAll(thumbLinks: MutableList<String>) {
        for (page in thumbLinks) {
            if (!downloadImageByKey(page)) {
                // didn't work for all thumbLinks; exit
                break
            }
        }
    }

    /**
     * Downloads the image at the given link by comparing against key.
     */
    @Throws(IOException::class)
    private fun downloadImageByKey(thumbLink: String): Boolean {
        // if index download
        if (InternetEater.downloadIndexHtml) {
            downloader.getIndex(thumbLink)
        }

        // get all images on page
        val relImages = getImagesOnPage(thumbLink)

        val absImages = absolutify(relImages, origUrl)

        // The first file to match the key wins. We could enhance this by looking for the
        // biggest image, but that would be slower and we already know the pattern from our first
        // try.
        for (image in absImages) {
            if (
                key.pattern.matcher(image).find() && getDepth(URI(image)) == key.depth
            ) {
                downloader.getIt(image)
                return true
            }
        }

        // No images matched the key
        return false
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

    /** Signifier for the pattern. */
    private class Key (val pattern: Pattern, val depth: Int)

    companion object {
        private val log: FluentLogger = FluentLogger.forEnclosingClass()
        private const val MIN_SIZE_IN_BYTES = 1024 * 10L // at least 10kB

        /**
         * Finds all images on the page and downloads the largest one. If a biggest image couldn't be
         * found, returns empty object.
         */
        @Throws(IOException::class)
        private fun downloadImageBySize(
            downloader: Downloader,
            origUrl: String,
            page: String,
            verboseLog: Boolean,
        ): ImageUriAndSize {
            if (verboseLog) {
                log.atInfo().log("Looking through page...")
            }
            // if index download
            if (InternetEater.downloadIndexHtml) {
                downloader.getIndex(page)
            }

            // get all images on page
            val relImages = getImagesOnPage(page)
            // TODO (nice to have): this could filter out redundant images, other servers, etc.
            val absImages = absolutify(relImages, origUrl)

            // Find largest image
            if (verboseLog) {
                log.atInfo().log("Getting sizes of all images on page...")
            }
            val biggestImage: ImageUriAndSize = getSizeOfBiggestImage(absImages)
            if (biggestImage.imageSize < MIN_SIZE_IN_BYTES) {
                return ImageUriAndSize.Companion.EMPTY // exit if one couldn't be found
            }

            // otherwise download
            downloader.getIt(biggestImage.uri)
            return biggestImage
        }

        /**
         * One way to get an image from a thumb link is to look for the biggest on the page and
         * dl that. This will build a strat for you after trying it on one page. Returns null if
         * it didn't work.
         */
        @Throws(IOException::class)
        fun tryBiggestImagePatternStrat(
            downloader: Downloader,
            origUrl: String,
            page: String,
        ): BiggestImagePatternStrat? {
            val biggestImage: ImageUriAndSize = downloadImageBySize(downloader, origUrl, page, true)
            if (biggestImage == ImageUriAndSize.EMPTY) {
                return null
            }

            // save the key
            val biggestImageKey: Key = formulateKey(biggestImage.uri!!)
            return BiggestImagePatternStrat(biggestImageKey, downloader, origUrl)
        }

        /** Returns the size of the biggest image on the page, or -1 if there was no clear winner.  */
        private fun getSizeOfBiggestImage(uris: MutableList<String>): ImageUriAndSize {
            val imagesAndSizes: MutableList<ImageUriAndSize> = getImageSizes(uris)
            val max = imagesAndSizes.maxByOrNull { it.imageSize }
            return max ?: ImageUriAndSize.EMPTY
        }

        /**
         * Get a map of images to sizes. What do if size can't be found? For now we just add those.
         */
        private fun getImageSizes(uris: MutableList<String>): MutableList<ImageUriAndSize> {
            return uris.distinct().map { ImageUriAndSize(it, getImageSize(it)) }.toMutableList()
        }

        /** Get the size of a image at a url from the header. Can be -1. Must be abs URI and image.  */
        private fun getImageSize(uri: String): Long {
            return try {
                ResourceOpener.getContentLength(uri)
            } catch (e: IOException) {
                -1
            }
        }

        /** Return the host pattern as a regex. */
        private fun formulatePattern(uri: String): Pattern {
            // we just want domain without subdomain
            var domain: String? = null
            try {
                val host = URL(uri).host
                domain = host!!.getDomainFromHost()
            } catch (e: MalformedURLException) {
                e.printStackTrace()
                throw RuntimeException("nope!")
            }

            // TEST THIS
            return Pattern.compile(domain) // TEST THIS
            // NO
        }

        /** Get the key (pattern and path depth) for the image. */
        private fun formulateKey(uri: String): Key {
            val pattern = formulatePattern(uri)
            val depth = getDepth(URI(uri))
            return Key(pattern, depth)
        }
    }
}
