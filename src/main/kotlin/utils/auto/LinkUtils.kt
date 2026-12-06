package utils.auto

import com.google.common.flogger.FluentLogger
import utils.isSameDomain
import utils.isSamePage
import utils.isSameServer
import java.net.URI
import java.net.URISyntaxException

/** Utils for comparing and finding URLs  */
object LinkUtils {
    private const val MINIMUM_SIZE = 10
    private val log: FluentLogger = FluentLogger.forEnclosingClass()
    /**
     * Takes a list of URLs and sees if the vast majority are direct images vs paths to pages.
     * Remove paths that don't have the same depth. Returns empty page if no links.
     */
    fun collapseOnSamePath(links: MutableList<URI>): PageOLinks {
        val linkPage = PageOLinks(links)

        // First see if there are enough to make an assessment
        if (linkPage.size() < MINIMUM_SIZE) {
            if (linkPage.size() == 0) {
                return PageOLinks.EMPTY
            }
            return linkPage
        }

        if (linkPage.hasMultipleImages()) {
            // If we have multiple (more than the minimum) images then save only the images
            linkPage.removeNonImages()
        } else {
            linkPage.removeImages()
        }

        // Now that we're all images or all paths, remove bad path depths
        linkPage.collapseDepth()

        return linkPage
    }

    /**
     * Remove links that are from other servers (others might be ads). Must be same HOST. Also removes
     * links that are the same page.
     * @param links a list of absolute links to images or image pages
     * @return a non-null list
     */
    @Throws(URISyntaxException::class)
    fun findOnSameServer(origUrl: String, links: List<String>): MutableList<URI> {
        val sameServerLinks: MutableList<URI> = ArrayList(links.size)
        for (link in links) {
            val uri = try {
                URI(link)
            } catch (_: URISyntaxException) {
                log.atInfo().log("Invalid URI: %s", link)
                continue
            }
            if (isSameServer(origUrl, uri) && !isSamePage(uri)) {
                sameServerLinks.add(uri)
            }
        }
        return sameServerLinks
    }

    /**
     * Remove links that are from other servers (others might be ads). Must be same domain (TLD and
     * SLD).
     * @param links a list of absolute links to images or image pages
     */
    @Throws(URISyntaxException::class)
    fun findOnSameDomain(origUrl: String, links: MutableList<String>): MutableList<URI> {
        val sameServerLinks: MutableList<URI> = ArrayList(links.size)
        for (link in links) {
            val uri = URI(link)
            if (isSameDomain(origUrl, uri) && !isSamePage(uri)) {
                sameServerLinks.add(uri)
            }
        }
        return sameServerLinks
    }

    fun discardLinksWithQueries(imgUris: MutableList<URI>): MutableList<URI> {
        val noQuery: MutableList<URI> = ArrayList(imgUris.size)
        for (img in imgUris) {
            if (img.getQuery() == null) {
                noQuery.add(img)
            }
        }
        return noQuery
    }
}
