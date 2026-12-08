package utils.auto

import com.google.common.flogger.FluentLogger
import main.InternetEater
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/* Utils for comparing and finding URLs.  */

/** Minimum number of links to make decisions on. */
private const val MININUM_NUM_LINKS = 10
/**
 * Minimum number of images to consider it mostly links to images. Fewer than this and we
 * consider it mostly links to pages.
 */
private const val LOTS_OF_IMAGES = 10

/** Logger for this file. */
private val log: FluentLogger = FluentLogger.forEnclosingClass()

/**
 * Takes a list of URLs and sees if the vast majority are direct images vs paths to pages.
 * Remove paths that don't have the same depth. Returns empty page if no links.
 */
fun collapseOnSamePath(links: MutableList<String>): PageOLinks {
    val linkPage = PageOLinks(links)

    // First see if there are enough to make an assessment
    if (linkPage.size() < MININUM_NUM_LINKS) {
        if (linkPage.size() == 0) {
            return PageOLinks.EMPTY
        }
        return linkPage
    }

    if (linkPage.hasLotsOfImages(LOTS_OF_IMAGES)) {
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
fun findOnSameServer(origUrl: String, links: List<String>): MutableList<String> {
    val sameServerLinks = ArrayList<String>(links.size)
    val originalUri = URI(origUrl)
    for (link in links) {
        val uri = try {
            URI(link)
        } catch (_: URISyntaxException) {
            log.atInfo().log("Invalid URI: %s", link)
            continue
        }
        if (isSameServer(originalUri, uri) && !uri.isSamePage()) {
            sameServerLinks.add(link)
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
fun findOnSameDomain(origUrl: String, links: MutableList<String>): MutableList<String> {
    val sameServerLinks = ArrayList<String>(links.size)
    val originalUri = URI(origUrl)
    for (link in links) {
        val uri = URI(link)
        if (isSameDomain(originalUri, uri) && !uri.isSamePage()) {
            sameServerLinks.add(link)
        }
    }
    return sameServerLinks
}

fun discardLinksWithQueries(imageLinks: MutableList<String>): MutableList<String> {
    val linksWithoutQueries = ArrayList<String>(imageLinks.size)
    for (link in imageLinks) {
        if (URI(link).query == null) {
            linksWithoutQueries.add(link)
        }
    }
    return linksWithoutQueries
}

/**
 * Returns an absolute URL for [maybePartialUrl] relative to [urlWithHost].
 * Handles absolute URLs and optionally converts HTTPS to HTTP.
 */
fun absolutify(maybePartialUrl: String, urlWithHost: String): String {
    return absolutify(maybePartialUrl, urlWithHost, InternetEater.terminateSsl)
}

/** Returns a brand new list of strings with each element absolutified. */
fun absolutify(
    maybePartialUrls: List<String>,
    fullUrl: String,
): MutableList<String> =
    maybePartialUrls.map { partial -> absolutify(partial, fullUrl, InternetEater.terminateSsl) }
        .toMutableList()

/** Visible for testing. */
internal fun absolutify(
    maybePartialUrl: String,
    urlWithHost: String,
    terminateSSL: Boolean
): String {
    val baseUri = URI(urlWithHost)
    // First check if we are terminating SSL and this is an https link. If so, convert to http.
    // It's absolute already, so no resolution is needed.
    val normalizedBase = if (terminateSSL && baseUri.scheme.equals("https", ignoreCase = true)) {
        baseUri.withScheme("http")
    } else {
        baseUri
    }
    // absolutify() actually already exists in the standard library, but it doesn't handle the SSL
    // termination, so we do it here.
    val absoluteUri = normalizedBase.resolve(maybePartialUrl).normalize()
    val resultUri = if (terminateSSL && absoluteUri.scheme.equals("https", ignoreCase = true)) {
        absoluteUri.withScheme("http")
    } else {
        absoluteUri
    }
    // for now, return the String
    return resultUri.toString()
}

/** Returns a brand new URI with the scheme replaced. */
private fun URI.withScheme(scheme: String): URI {
    val uriString = toString()
    val schemeEnd = uriString.indexOf(':')
    return URI(scheme + uriString.substring(schemeEnd))
}

/** Is this the same server as [origUri]? Handles relative links. Different subdomains return false. */
@Throws(URISyntaxException::class)
private fun isSameServer(origUri: URI, link: URI): Boolean {
    if (link.host == null) {
        return true
    }
    return link.bareDomain() == origUri.bareDomain()
}

/**
 * Returns the bare domain (host without subdomain). If invalid, returns the full host string.
 */
private fun URI.bareDomain(): String? {
    if (host.indexOf('.') == host.lastIndexOf('.')) {
        return host
    }
    return host.substringAfter('.')
}

/** Is this the same domain as [origUrl], excluding subdomains? Handles relative links. */
@Throws(URISyntaxException::class)
fun isSameDomain(origUrl: URI, link: URI): Boolean {
    val host = link.host ?: return true

    try {
        val domain = host.getDomainFromHost()
        val origDomain = origUrl.host.getDomainFromHost()
        return origDomain == domain
    } catch (mue: MalformedURLException) {
        throw URISyntaxException("$host or $origUrl", mue.toString())
    }
}

/** Makes sure this link doesn't just point to this page. */
private fun URI.isSamePage(): Boolean = this.path == "/"

/**
 * Gets the domain, which includes the TLD and the SLD. Argument must only include a valid host.
 */
@Throws(MalformedURLException::class)
fun String.getDomainFromHost(): String {
    val count = count(this, '.')
    if (count == 1L) {
        return this
    } else if (count > 1) {
        val ultimate = this.lastIndexOf('.')
        val penultimate = this.substring(0, ultimate).lastIndexOf('.')
        return this.substring(penultimate + 1)
    }
    throw MalformedURLException(this)
}

/** Counts the number of occurrences of [c] in [host]. */
private fun count(host: String, c: Char): Long =
    host.chars().filter { ch -> ch == c.code }.count()

/**
 * Gets the number of parts in a path after trimming starting and ending slashes.
 * Behavior for an empty path is undefined (currently returns 1).
 */
fun getDepth(uri: URI): Int {
    return getDepth(uri.path)
}

/** Gets path depth from a URL string while ignoring its authority, query, and fragment. */
fun getDepth(url: String): Int {
    var path = URI(url).path
    while (path.startsWith("/")) {
        path = path.substring(1)
    }
    if (path.endsWith("/")) {
        path = path.substring(0, path.length - 1)
    }
    val slashes = path.chars().filter { ch -> ch == '/'.code }.count().toInt()
    return slashes + 1
}
