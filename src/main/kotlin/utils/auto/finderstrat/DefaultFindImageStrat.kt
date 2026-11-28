package utils.auto.finderstrat

import com.google.common.flogger.FluentLogger
import utils.ImageFinderUtils
import utils.ResourceOpener
import utils.auto.LinkUtils
import utils.auto.PageOLinks
import utils.auto.Solution
import utils.auto.finderstrat.NoImages.Companion.NO_IMAGES
import java.io.IOException
import java.net.URISyntaxException

class DefaultFindImageStrat(private val images: MutableList<String>) :
    Solution.FindImageStrategy {

    override fun getImages(): MutableList<String> {
        return images
    }

    companion object {
        private val log: FluentLogger = FluentLogger.forEnclosingClass()

        /** never returns null  */
        @JvmStatic
        @Throws(IOException::class, URISyntaxException::class)
        fun findAllThumbnailLinks(origUrl: String): Solution.FindImageStrategy {
            // Get non-empty list of thumbs
            var thumbLinks: MutableList<String>
            ResourceOpener.getReaderForLink(origUrl).use { reader ->
                log.atInfo().log("Finding all thumbs...")
                // Get all links surrounding an image (thumbLinks)
                thumbLinks = ImageFinderUtils.getImgLinks(reader)
                if (thumbLinks.isEmpty()) {
                    return NO_IMAGES
                }
            }
            // Absolutify
            thumbLinks = utils.StringUtils.absolutify(thumbLinks, origUrl)
            // Remove ones from other servers
            var thumbUris: MutableList<java.net.URI> =
                LinkUtils.findOnSameServer(origUrl, thumbLinks)
            if (thumbUris.isEmpty()) {
                thumbUris = LinkUtils.findOnSameDomain(origUrl, thumbLinks)
            }
            // Make sure all same path type and depth
            val pageOLinks: PageOLinks = LinkUtils.collapseOnSamePath(thumbUris)
            if (pageOLinks.isEmpty()) {
                return NO_IMAGES
            }

            // Make sure at least 5 getLinks
            if (pageOLinks.size() < 5) {
                log.atWarning()
                    .log(java.lang.String.format("Not many images (%d).", pageOLinks.size()))
            }

            return DefaultFindImageStrat(pageOLinks.getLinks())
        }
    }
}
