package utils.auto.dlstrat

import com.google.common.flogger.FluentLogger
import main.Downloader
import main.InternetEater
import utils.StringUtils
import utils.auto.Solution
import java.io.IOException

/** Used at a site that has a bunch of tiny gifs and pngs and one big jpg image  */
class LongestUrlStrat private constructor(
    /** a valid minimum length or -1 */
    private val minLen: Long = -1,
    private val downloader: Downloader,
    private val origUrl: String
) : Solution.DownloadStrategy {

    @Throws(IOException::class)
    override fun downloadAll(thumbLinks: MutableList<String>) {
        val mutableCopy: MutableList<String> = thumbLinks.toMutableList() // creates copy
        val toRemove: MutableList<String> = mutableListOf()
        // Try pattern way first
        if (minLen != -1L) {
            for (thumbLink in mutableCopy) {
                if (getImageByMinLen(thumbLink)) {
                    toRemove.add(thumbLink)
                } else {
                    // didn't work for all thumbLinks; exit
                    break
                }
            }
        }

        // Remove any that worked
        mutableCopy.removeAll(toRemove)

        if (toRemove.isNotEmpty()) {
            // then we downloaded some, success
            return
        }


        // Otherwise we should check manually
        throw UnsupportedOperationException("Tried our best.")
    }

    /**
     * Download all images at the given link by checking min length
     */
    @Throws(IOException::class)
    private fun getImageByMinLen(thumbLink: String): Boolean {
        // Get all images on the page
        // match image by being greater than min length
        // download it

        if (InternetEater.downloadIndexHtml) {
            downloader.getIt(thumbLink)
        }

        // get all images on page
        val relImages = getImagesOnPage(thumbLink)

        val absImages: MutableList<String> = StringUtils.absolutify(relImages, origUrl)
        for (image in absImages) {
            if (image.length > minLen) {
                downloader.getIt(image)
                return true
            }
        }

        // No images matched the pattern
        return false
    }

    /** A duplicate of ImageUriAndSize, but for this. */
    private class UriAndUriLength(
        val uri: String? = null,
        val uriLength: Long = -1
    )

    companion object {
        private const val DELTA = 10 // ten character delta
        private val log: FluentLogger = FluentLogger.forEnclosingClass()

        /**
         * One way to get an image from a thumb link is to look for the longest on the page and dl that.
         * This will build a strat for you after trying it on one page.
         */
        @Throws(IOException::class)
        fun tryLongestUrlStrat(
            downloader: Downloader,
            origUrl: String,
            page: String,
        ): LongestUrlStrat? {
            log.atInfo().log("Looking through page...")
            if (InternetEater.downloadIndexHtml) {
                downloader.getIt(page)
            }

            // get all images on page
            val relImages = getImagesOnPage(page)

            // todo (nice) this should filter out redundant images, other servers, etc.
            val absImages = StringUtils.absolutify(relImages, origUrl)
            val biggestImage = getLenOfBiggestUrl(absImages)
            if (biggestImage.uriLength == -1L) {
                return null
            }
            // otherwise download
            downloader.getIt(biggestImage.uri)
            // save the pattern
            val minLen = figureOutMinLen(biggestImage.uriLength)
            return LongestUrlStrat(minLen, downloader, origUrl)
        }

        /** Returns the len of the longest url on the page, or -1 if there was no clear winner.  */
        private fun getLenOfBiggestUrl(uris: MutableList<String>): UriAndUriLength {
            // Get all the lengths
            var imagesAndLens: MutableList<UriAndUriLength> = getUrlLengths(uris)
            imagesAndLens = removeEmpties(imagesAndLens)
            // we don't use this, but might want to later
            val averageLength: Double = getMeanOfLengths(imagesAndLens)
            // get biggest len
            val biggest: UriAndUriLength = getBiggestLen(imagesAndLens) ?: return UriAndUriLength()

            // see if differences is greater than delta
            val averageMinusLargest: Double =
                getMeanOfLengthsMinusBiggest(imagesAndLens, biggest.uriLength)
            if ((biggest.uriLength - averageMinusLargest) > DELTA) {
                return biggest
            }

            return UriAndUriLength()
        }

        private fun getMeanOfLengthsMinusBiggest(
            imagesAndLens: MutableList<UriAndUriLength>,
            biggest: Long
        ): Double {
            // If there are MULTIPLE biggest items, THIS REMOVES all of them
            val copy = imagesAndLens.filter { it.uriLength != biggest }.toMutableList()
            return getMeanOfLengths(copy)
        }

        // Biggest len or null
        private fun getBiggestLen(imagesAndLens: MutableList<UriAndUriLength>): UriAndUriLength? {
            val answer = imagesAndLens.maxBy { x: UriAndUriLength -> x.uriLength }
            if (answer.uriLength <= 0) {
                return null
            }
            return answer
        }

        // remove lengths -1 and 0
        private fun removeEmpties(imagesAndLens: MutableList<UriAndUriLength>):
            MutableList<UriAndUriLength> = imagesAndLens.filter { it.uriLength > 0 }.toMutableList()


        private fun getMeanOfLengths(imagesAndLens: MutableList<UriAndUriLength>): Double {
            var sum = 0L
            for (item in imagesAndLens) {
                sum += item.uriLength
            }
            return sum / imagesAndLens.size.toDouble()
        }

        /* Get a map of images to sizes. What do if size can't be found? For now we just add those. */
        private fun getUrlLengths(uris: MutableList<String>): MutableList<UriAndUriLength> {
            return uris.map { uri: String ->
                UriAndUriLength(
                    uri,
                    getUrlLength(uri)
                )
            }.toMutableList()
        }

        /** Get length of uri. Returns -1 if null.  */
        private fun getUrlLength(uri: String): Long = try {
            uri.length.toLong()
        } catch (e: Exception) {
            -1L
        }

        /** only keep host  */
        private fun figureOutMinLen(uriLen: Long) = uriLen - (2 * DELTA)

    }
}
