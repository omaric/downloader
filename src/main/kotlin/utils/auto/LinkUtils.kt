package utils.auto

import utils.StringUtils
import java.net.URI
import java.net.URISyntaxException

/** Utils for comparing and finding URLs  */
object LinkUtils {
    /**
     * Takes a list of URLs and sees if the vast majority are direct images vs paths to pages.
     * Remove paths that don't have the same depth. Returns empty page if no links.
     */
    fun collapseOnSamePath(links: MutableList<URI>): PageOLinks {
        val linkPage = PageOLinks(links)

        // remove bad path types
        if (linkPage.areMostlyImages()) {
            linkPage.removeNonImages()
        } else {
            linkPage.removeImages()
        }

        // remove bad path depths
        if (linkPage.size() == 0) {
            return PageOLinks.EMPTY
        }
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
            val uri = URI(link)
            if (StringUtils.isSameServer(origUrl, uri) && !StringUtils.isSamePage(uri)) {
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
            if (StringUtils.isSameDomain(origUrl, uri) && !StringUtils.isSamePage(uri)) {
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
