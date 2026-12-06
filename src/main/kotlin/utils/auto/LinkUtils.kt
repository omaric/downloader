package utils.auto

import com.google.common.flogger.FluentLogger
import main.InternetEater
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.util.Locale
import java.util.function.IntPredicate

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
            if (isSameServer(URI(origUrl), uri) && !uri.isSamePage()) {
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
            if (isSameDomain(URI(origUrl), uri) && !uri.isSamePage()) {
                sameServerLinks.add(uri)
            }
        }
        return sameServerLinks
    }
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

/**
 * Returns an absolute URL for [maybePartialUrl] relative to [urlWithHost].
 * Handles absolute URLs and optionally converts HTTPS to HTTP.
 */
@Suppress("SpellCheckingInspection")
fun absolutify(maybePartialUrl: String, urlWithHost: String): String {
    try {
        return absolutify(maybePartialUrl, urlWithHost, InternetEater.terminateSsl)
    } catch (npe: NullPointerException) {
        println(String.format("absolutify %s %s ", maybePartialUrl, urlWithHost))
        throw npe
    }
}

/** Returns a brand new list of strings with each element absolutified. */
fun absolutify(
    maybePartialUrls: List<String>,
    fullUrl: String,
): MutableList<String> =
    maybePartialUrls.map { partial -> absolutify(partial, fullUrl) }.toMutableList()

/** Visible for testing. */
fun absolutify(
    maybePartialUrl: String,
    urlWithHost: String,
    terminateSSL: Boolean
): String {
    if (maybePartialUrl.lowercase().startsWith("http")) {
        if (maybePartialUrl.lowercase(Locale.getDefault()).startsWith("https") && terminateSSL) {
            return "http" + maybePartialUrl.substring(5)
        }
        return maybePartialUrl
    } else if (maybePartialUrl.startsWith("//")) {
        return try {
            val protocol = URL(urlWithHost).protocol + ":"
            protocol + maybePartialUrl
        } catch (e: MalformedURLException) {
            throw RuntimeException(e)
        }
    }

    val url = try {
        URL(urlWithHost)
    } catch (e: MalformedURLException) {
        throw RuntimeException(e)
    }

    val protocol = if (terminateSSL) "http" else url.protocol
    val protocolAndHost = "$protocol://${url.host}"

    return if (maybePartialUrl.startsWith("/")) {
        protocolAndHost + maybePartialUrl
    } else {
        "$protocolAndHost/$maybePartialUrl"
    }
}

/** Is this the same server as [origUri]? Handles relative links. Different subdomains return false. */
@Throws(URISyntaxException::class)
fun isSameServer(origUri: URI, link: URI): Boolean {
    if (link.host == null) {
        return true
    }
    return link.bareDomain() == origUri.bareDomain()
}

/**
 * Returns the bare domain (host without subdomain). If invalid, returns the full host string.
 */
fun URI.bareDomain(): String? {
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
fun URI.isSamePage(): Boolean = this.path == "/"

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
    var path = uri.path
    while (path.startsWith("/")) {
        path = path.substring(1)
    }
    if (path.endsWith("/")) {
        path = path.substring(0, path.length - 1)
    }
    val slashes = path.chars().filter { ch -> ch == '/'.code }.count().toInt()
    return slashes + 1
}
