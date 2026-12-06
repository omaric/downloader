package utils

import main.InternetEater
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.util.Locale
import java.util.function.IntPredicate

/** Returns the last number in a string, or an empty string. */
fun getLastNumberInString(str: String): String {
    for (to in str.length - 1 downTo 0) {
        if (Character.isDigit(str[to])) {
            var from = to - 1
            while (from >= 0 && Character.isDigit(str[from])) {
                from--
            }
            return str.substring(from + 1, to + 1)
        }
    }
    return ""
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

/** Returns a brand new list of strings with each element absolutified. */
fun absolutify(
    maybePartialUrls: List<String>,
    fullUrl: String
): MutableList<String> = maybePartialUrls.map { partial -> absolutify(partial, fullUrl) }.toMutableList()

/** Is this the same server as [origUrl]? Handles relative links. Different subdomains return false. */
@Throws(URISyntaxException::class)
fun isSameServer(origUrl: String, link: URI): Boolean {
    if (link.host == null) {
        return true
    }
    val origUri = URI(origUrl)
    return link.bareDomain() == origUri.bareDomain()
}

/** Is this the same domain as [origUrl], excluding subdomains? Handles relative links. */
@Throws(URISyntaxException::class)
fun isSameDomain(origUrl: String, link: URI): Boolean {
    val host = link.host ?: return true

    try {
        val domain = host.getDomainFromHost()
        val origDomain = URI(origUrl).host.getDomainFromHost()
        return origDomain == domain
    } catch (mue: MalformedURLException) {
        throw URISyntaxException(host + " or " + origUrl, mue.toString())
    }
}

/** Makes sure this link doesn't just point to this page. */
fun isSamePage(link: URI): Boolean = link.path == "/"

/** Checks whether a URI has an image extension. */
fun isImage(uri: URI): Boolean {
    val path = uri.path.lowercase(Locale.getDefault())
    return path.endsWith(".png") || path.endsWith(".jpeg") || path.endsWith(".jpg") ||
        path.endsWith(".gif") || path.endsWith(".webp")
}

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
    val slashes = path.chars().filter(IntPredicate { ch -> ch == '/'.code }).count().toInt()
    return slashes + 1
}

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
    host.chars().filter(IntPredicate { ch -> ch == c.code }).count()

/**
 * Returns the bare domain (host without subdomain). If invalid, returns the full host string.
 */
fun URI.bareDomain(): String? {
    if (host.indexOf('.') == host.lastIndexOf('.')) {
        return host
    }
    return host.substringAfter('.')
}
