package utils.auto.dlstrat

import com.google.common.flogger.FluentLogger
import jdk.nashorn.internal.objects.annotations.Getter
import main.Downloader
import main.InternetEater
import utils.ResourceOpener
import utils.StringUtils
import utils.auto.Solution
import java.io.IOException
import java.net.MalformedURLException
import java.net.URL
import java.util.Optional
import java.util.regex.Pattern
import java.util.stream.Collectors

/**
 * Use pattern to find biggest image instead of getting size every time. Faster than the other one, but may be buggy.
 *
 */
class BiggestImagePatternStrat private constructor(
    private val pattern: Pattern,
    private val downloader: Downloader,
    private val origUrl: String,
) : Solution.DownloadStrategy {

    @Throws(IOException::class)
    override fun downloadAll(thumbLinks: MutableList<String>) {
        for (page in thumbLinks) {
            if (!downloadImageByPattern(page)) {
                // didn't work for all thumbLinks; exit
                break
            }
        }
    }

    /**
     * Download the image at the given link by comparing against pattern.
     * Why didn't we like this idea? It should speed things up.
     */
    @Throws(IOException::class)
    private fun downloadImageByPattern(thumbLink: String): Boolean {
        // Get all images on the page
        // find biggest
        // download it

        // if index download

        if (InternetEater.downloadIndexHtml) {
            downloader.getIt(thumbLink)
        }

        // get all images on page
        val relImages = getImagesOnPage(thumbLink)

        val absImages = StringUtils.absolutify(relImages, origUrl)
        for (image in absImages) {
            if (pattern.matcher(image).find()) {
                downloader.getIt(image)
                return true
            }
        }

        // No images matched the pattern
        return false
    }

    /**
     * Immutable info class storing image uri and size in bytes
     */
    private class ImageUriAndSize(
        val uri: String? = null,
        val imageSize: Long = -1) {

        companion object {
            val EMPTY = ImageUriAndSize()
        }
    }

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
                downloader.getIt(page)
            }

            // get all images on page
            val relImages = getImagesOnPage(page)
            // todo (nice) this should filter out redundant images, other servers, etc.
            val absImages = StringUtils.absolutify(relImages, origUrl)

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
            // Maybe we could fall back on pattern if no max image could be found.
        }

        /**
         * One way to get an image from a thumb link is to look for the biggest on the page and dl that.
         * This will build a strat for you after trying it on one page. Returns null if it didn't work.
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

            // save the pattern
            val biggestImagePattern: Pattern = figureOutPattern(biggestImage.uri!!)
            return BiggestImagePatternStrat(biggestImagePattern, downloader, origUrl)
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
            return uris.distinct().map { uri: String ->
                ImageUriAndSize(uri, getImageSize(uri))
            }.toMutableList()
        }

        /** Get the size of a image at a url from the header. Can be -1. Must be abs URI and image.  */
        private fun getImageSize(uri: String): Long {
            return try {
                ResourceOpener.getContentLength(uri)
            } catch (e: IOException) {
                -1
            }
        }

        /**
         * TODO (nice) Right now we just grab host, but we should grab all paths and subpaths
         * And return a list of patterns
         * and compare with bad images on the page to see what's the best way to get pattern.  */
        private fun figureOutPattern(uri: String): Pattern {
            // we just want domain without subdomain
            var domain: String? = null
            try {
                val host = URL(uri).host
                domain = StringUtils.getDomain(host!!)
            } catch (e: MalformedURLException) {
                e.printStackTrace()
                throw RuntimeException("nope!")
            }

            // TEST THIS
            return Pattern.compile(domain) // TEST THIS
            // NO
        }
    }
}
