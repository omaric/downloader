package utils.auto.finderstrat

import com.google.common.flogger.FluentLogger
import utils.ResourceOpener
import utils.StringUtils
import utils.auto.LinkUtils
import utils.auto.PageOLinks
import utils.auto.Solution
import utils.auto.dlstrat.getImagesOnPage
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException

/**
 * A strategy for finding JS-enabled thumbnails. Looks for any large images on the page without
 * links. i.e. Imgur stores image in full size, resizing using JS.
 */
class NonThumbStrat(private val images: MutableList<String>) : Solution.FindImageStrategy {
    override fun getImages(): MutableList<String> = images

    companion object {
        val log: FluentLogger = FluentLogger.forEnclosingClass()

        @Throws(IOException::class, URISyntaxException::class)
        fun findBigImages(origUrl: String): Solution.FindImageStrategy {
            // Get non-empty list of thumbs
            var origUrl = origUrl
            var images: MutableList<String>
            ResourceOpener.getReaderForLink(origUrl).use { reader ->
                log.atInfo().log("Finding large images...")
                // Get all links surrounding an image (thumbLinks)
                // TODO move these utils to one class?
                images = getImagesOnPage(origUrl)
                if (images.isEmpty()) {
                    return NoImages.NO_IMAGES
                }
            }
            // Absolutify
            images = StringUtils.absolutify(images, origUrl)
            // Remove ones from other servers
            // TODO working w file now, remove hardcoding
            if (true) {
                origUrl = "https://i.imgur.com"
            }
            var imgUris: MutableList<URI> = LinkUtils.findOnSameServer(origUrl, images)
            imgUris = LinkUtils.discardLinksWithQueries(imgUris)

            // Make sure all same path type and depth
            val pageOLinks: PageOLinks = LinkUtils.collapseOnSamePath(imgUris)
            if (pageOLinks.isEmpty()) {
                return NoImages.NO_IMAGES
            }

            // Make sure at least 5 getLinks
            if (pageOLinks.size() < 5) {
                log.atWarning()
                    .log(String.format("Not many images (%d).", pageOLinks.size()))
            }

            return NonThumbStrat(pageOLinks.getLinks())
        }
    }
}
