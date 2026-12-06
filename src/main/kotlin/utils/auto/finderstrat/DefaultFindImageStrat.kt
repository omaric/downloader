package utils.auto.finderstrat

import com.google.common.flogger.FluentLogger
import utils.ImageFinderUtils
import utils.ResourceOpener
import utils.auto.PageOLinks
import utils.auto.Solution
import utils.auto.absolutify
import utils.auto.collapseOnSamePath
import utils.auto.findOnSameDomain
import utils.auto.findOnSameServer
import utils.auto.finderstrat.NoImages.Companion.NO_IMAGES
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException

/**
 * Returns either a list of images or a list of paths. If paths, each path should lead to an
 * image.
 */
class DefaultFindImageStrat(private val images: MutableList<String>) :
    Solution.FindImageStrategy {

    override fun getList(): MutableList<String> {
        return images
    }

    companion object {
        private val log: FluentLogger = FluentLogger.forEnclosingClass()

        /** never returns null  */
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
            val absLinks = absolutify(thumbLinks, origUrl)
            // Remove ones from other servers
            var thumbUris: MutableList<URI> = findOnSameServer(origUrl, absLinks)
            if (thumbUris.isEmpty()) {
                thumbUris = findOnSameDomain(origUrl, absLinks)
            }
            // Make sure all same path type and depth
            val pageOLinks: PageOLinks = collapseOnSamePath(thumbUris)
            if (pageOLinks.isEmpty()) {
                return NO_IMAGES
            }

            // Make sure at least 5 getLinks
            // TODO: TIE THIS TO MIN GALLERY SIZE IN COUNTABLE PATH SET
            if (pageOLinks.size() < 5) {
                log.atWarning()
                    .log(java.lang.String.format("Not many images (%d).", pageOLinks.size()))
            }

            return DefaultFindImageStrat(pageOLinks.getLinks())
        }
    }
}
