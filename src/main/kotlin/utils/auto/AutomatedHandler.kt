package utils.auto

import com.google.common.flogger.FluentLogger
import main.Downloader
import utils.auto.Solution.DownloadStrategy
import utils.auto.Solution.FindImageStrategy
import utils.auto.Solution.NextPageStrategy
import utils.auto.dlstrat.BiggestImagePatternStrat.Companion.tryBiggestImagePatternStrat
import utils.auto.dlstrat.DirectImageStrat.Companion.tryDirectImageStrat
import utils.auto.dlstrat.LongestUrlStrat.Companion.tryLongestUrlStrat
import utils.auto.dlstrat.SecondImageStrat.Companion.getSecondImage
import utils.auto.finderstrat.DefaultFindImageStrat
import utils.auto.finderstrat.NoImages
import utils.auto.nextpagestrat.ArrowNextPageStrat.Companion.tryArrowNextPageStrat
import java.io.IOException
import java.net.URISyntaxException

/** Main class for our Automated Handler. Uses "AI" to determine what we want to download.  */
class AutomatedHandler(
    val origUrl: String,
    val downloader: Downloader,
) {

    /**
     * Use intelligence to figure out what we want to download: Look for all image links (thumbs) on
     * the page, find the ones linking an image or a page with an image on the same server. Find a way
     * to download image. downloadAll images using the same strategy we used to get one image.
     * Save site to json file and reuse?
     */
    @Throws(IOException::class, URISyntaxException::class)
    fun handle() {
        // Currently unsupported
        // soln = findSolutionFromCache()

        // Get all the thumbnail links at this page
        // Note that our thumbs might not be thumbs.
        // TODO (nice) find other pages (e.g. multiple pages of thumbs)
        val thumbsStrat = findAllThumbnailLinks()
        if (thumbsStrat == null) {
            logger.atInfo().log("Couldn't figure out how to find any images.")
            return
        }
        val thumbLinks = thumbsStrat.getList()
        logger.atInfo().log(String.format("Found %d thumbs.", thumbLinks.size))
        if (thumbLinks.isEmpty()) {
            return
        }
        // Download one to see the best way to download
        val firstThumbLink = thumbLinks.removeFirst()
        val dlStrat = findDownloadSolution(firstThumbLink)
        if (dlStrat == null) {
            logger.atInfo().log("Couldn't find how to download images from list of thumbs.")
            return
        }
        // Now use that strategy for the rest of them
        dlStrat.downloadAll(thumbLinks)

        // next page strat goes here
    }

    /**
     * Find all the thumbnail getLinks. Strategy is to find all thumbs that point to the same server,
     * excluding self-redirects. Right now, it only uses one strategy.
     *
     * @return a strategy, maybe null
     */
    @Throws(IOException::class, URISyntaxException::class)
    private fun findAllThumbnailLinks(): FindImageStrategy? {
        val fis = DefaultFindImageStrat.findAllThumbnailLinks(origUrl)
        return if (fis == NoImages.NO_IMAGES) {
            null
        } else {
            fis
        }
    }

    /**
     * Finds a solution, might downloadAll one item to do it. imageLinks must be absolute.
     */
    @Throws(IOException::class)
    private fun findDownloadSolution(imageLink: String): DownloadStrategy? {
        logger.atInfo().log("Seeing which image to downloadAll at thumbs...")
        // First see if these are just plain thumbnails
        var strat: DownloadStrategy? = tryDirectImageStrat(
            downloader,
            origUrl,
            imageLink
        )
        if (strat != null) {
            // It worked, return this strat
            logger.atInfo().log("Using direct image strat")
            return strat
        }

        // Find image by the biggest pattern. This may be buggy.
        strat = tryBiggestImagePatternStrat(
            downloader, origUrl,
            imageLink
        )
        if (strat != null) {
            // It worked, return this strat
            logger.atInfo().log("Using biggest image pattern strat")
            return strat
        }

        // update
        strat = tryLongestUrlStrat(downloader, origUrl, imageLink)
        if (strat != null) {
            logger.atInfo().log("Using longest url strat")
            return strat
        }

        logger.atInfo().log("Using second image strat")
        return getSecondImage(downloader, origUrl, imageLink)
    }


    // Unused for now
    @Throws(IOException::class)
    private fun findNextPageStrat(url: String): NextPageStrategy? {
        logger.atInfo().log("Looking for next page...")
        // First look for arrow
        val strat: NextPageStrategy? = tryArrowNextPageStrat(url)
        if (strat != null) {
            // It worked, return this strat
            logger.atInfo().log("Using arrow link strat")
            return strat
        }

        logger.atInfo().log("No next page found.")
        return null
    }

    companion object {
        private val logger: FluentLogger = FluentLogger.forEnclosingClass()
    }
}
