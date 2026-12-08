package utils.auto.finderstrat

import com.google.common.flogger.FluentLogger
import utils.ResourceOpener
import utils.auto.PageOLinks
import utils.auto.Solution
import utils.auto.absolutify
import utils.auto.collapseOnSamePath
import utils.auto.discardLinksWithQueries
import utils.auto.dlstrat.getImagesOnPage
import utils.auto.findOnSameDomain
import utils.auto.findOnSameServer
import utils.auto.finderstrat.NoImages.Companion.NO_IMAGES
import java.io.IOException
import java.net.URISyntaxException

/**
 * A strategy for finding JS-enabled thumbnails. Looks for any large images on the page without
 * links. i.e. Imgur stores image in full size, resizing using JS.
 */
class NonThumbStrat(private val images: MutableList<String>) : Solution.FindImageStrategy {
    override fun getList(): MutableList<String> = images

    companion object {
        val log: FluentLogger = FluentLogger.forEnclosingClass()

        @Throws(IOException::class, URISyntaxException::class)
        fun findBigImages(origUrl: String): Solution.FindImageStrategy {
            // Get non-empty list of thumbs
            var images: MutableList<String>
            ResourceOpener.getReaderForLink(origUrl).use { reader ->
                log.atInfo().log("Finding large images...")
                // Get all links surrounding an image (thumbLinks)
                // TODO move these utils to one class?
                images = getImagesOnPage(origUrl)
                if (images.isEmpty()) {
                    return NO_IMAGES
                }
            }
            // Absolutify
            val absLinks = absolutify(images, origUrl)
            // Remove ones from other servers
            var imageLinksOnHost: MutableList<String> = findOnSameServer(origUrl, absLinks)
            if (imageLinksOnHost.isEmpty()) {
                imageLinksOnHost = findOnSameDomain(origUrl, absLinks)
            }
            val linksWithoutQueries = discardLinksWithQueries(imageLinksOnHost)

            // Make sure all same path type and depth
            val pageOLinks: PageOLinks = collapseOnSamePath(linksWithoutQueries)
            if (pageOLinks.isEmpty()) {
                return NO_IMAGES
            }

            // Make sure at least 5 getLinks
            // TODO: TIE THIS TO MIN GALLERY SIZE IN COUNTABLE PATH SET
            if (pageOLinks.size() < 5) {
                log.atWarning()
                    .log(String.format("Not many images (%d).", pageOLinks.size()))
            }

            return NonThumbStrat(pageOLinks.getLinks())
        }
    }
}
