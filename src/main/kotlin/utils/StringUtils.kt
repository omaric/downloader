package utils

import main.InternetEater
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.util.Locale
import java.util.function.IntPredicate
import java.util.stream.Collectors

/** Utilities.   */
// TODO More tests
// TODO Consider moving to top-level function.
class StringUtils {
    companion object {
        /** Returns last number in a String or empty string  */
        fun getLastNumberInString(str: String): String
        {
            // Work your way backwards through the string until we find a digit
            for (to in str.length - 1 downTo 0) {
                if (Character.isDigit(str.get(to))) {
                    // to is the end digit's position
                    // Find from, the beginning digit's position
                    var from: Int = to - 1
                    while (from >= 0 && Character.isDigit(str.get(from))) {
                        from--
                    }
                    // from is either not a digit or is -1
                    from++
                    return str.substring(from, to + 1)
                }
            }
            return ""
        }

        /**
         * Returns https://google.com/stuff for (stuff, https://google.com/other). Handles cases
         * where maybePartialUrl is an absolute urls, too. Throws for bad urls. May turn off HTTPS
         * optionally. Arguments cannot be null. Return value will not be null.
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

        // Visible for testing
        fun absolutify(
            maybePartialUrl: String,
            urlWithHost: String,
            terminateSSL: Boolean
        ): String {
            // First check if it's already absolute
            if (maybePartialUrl.lowercase().startsWith("http")) {
                // It is. Now check terminateSSL.
                if (maybePartialUrl.lowercase(Locale.getDefault())
                        .startsWith("https") && terminateSSL
                ) {
                    return "http" + maybePartialUrl.substring(5) // yes
                }
                return maybePartialUrl // no, don't need to terminate ssl
            } else if (maybePartialUrl.startsWith("//")) {
                // Sometimes url starts with //
                try {
                    val protocol = URL(urlWithHost).protocol + ":"
                    return protocol + maybePartialUrl
                } catch (e: MalformedURLException) {
                    throw RuntimeException(e)
                }
            }

            // URL is definitely partial. If urlWithHost also has a path, remove it.
            var url: URL? = null
            try {
                url = URL(urlWithHost)
            } catch (e: MalformedURLException) {
                throw RuntimeException(e)
            }

            // terminate ssl in urlWithHost?
            val protocol = if (terminateSSL) "http" else url.getProtocol()
            val protocolAndHost = protocol + "://" + url.getHost() // assumes no port #

            // Put it together
            return if (maybePartialUrl.startsWith("/")) {
                protocolAndHost + maybePartialUrl // already has slash
            } else {
                protocolAndHost + "/" + maybePartialUrl
            }
        }

        /** Returns a brand new list of strings with each element absolutified. Args mustn't be null.  */
        fun absolutify(
            maybePartialUrls: List<String>,
            fullUrl: String
        ): MutableList<String> {
            return maybePartialUrls.map { partial: String -> absolutify(partial, fullUrl) }.toMutableList()
        }

        /**
         * Is this the same server as the origUrl? Handles relative links. Diff subdomains return false.
         */
        @Throws(URISyntaxException::class)
        fun isSameServer(origUrl: String, link: URI): Boolean {
            if (link.host == null) {
                return true
            } else {
                val origUri = URI(origUrl)
                return link.bareDomain() == origUri.bareDomain()
            }
        }

        /**
         * Is this the same domain as the origUrl (excludes subdomain)? Handles relative links.
         * origUrl must be absolute.
         */
        @Throws(URISyntaxException::class)
        fun isSameDomain(origUrl: String, link: URI): Boolean {
            val host = link.host ?: return true

            try {
                val domain = getDomain(host)
                val origDomain = getDomain(URI(origUrl).host)
                return origDomain == domain
            } catch (mue: MalformedURLException) {
                throw URISyntaxException(host + " or " + origUrl, mue.toString())
            }
        }

        /**
         * Makes sure this link doesn't just point to this page (we're assuming they have the same server).
         * Could be better. Right now only checks zero path.
         */
        fun isSamePage(link: URI): Boolean {
            return link.getPath() == "/"
        }

        /** Checks extension for an image extension.  */ // TODO Keep everything as a String and only convert to URI when needed (not often)
        fun isImage(uri: URI): Boolean {
            val p = uri.getPath().lowercase(Locale.getDefault())
            // No need for constants here
            return p.endsWith(".png") || p.endsWith(".jpeg") || p.endsWith(".jpg") || p.endsWith(".gif")
                || p.endsWith(".webp")
        }

        /**
         * Gets number of parts in a path after trimming starting and ending slashes.
         * Behavior for empty path is undefined (currently returns 1).
         * TODO: Test. Move to HTMLUtils.
         */
        fun getDepth(uri: URI): Int {
            var path = uri.getPath()
            // Remove start and ending slashes. Should work even on empty string or slash-slash string.
            while (path.startsWith("/")) {
                path = path.substring(1)
            }
            if (path.endsWith("/")) {
                path = path.substring(0, path.length - 1)
            }
            // count slashes
            val slashes =
                path.chars().filter(IntPredicate { ch: Int -> ch == '/'.code }).count().toInt()
            // depth is number of segments, which is slashes + 1
            return slashes + 1
        }

        /**
         * Gets the domain, which includes the TLD and the SLD. Argument most only include a valid
         * host.
         */
        @Throws(MalformedURLException::class)
        fun getDomain(host: String): String {
            val count = count(host, '.')
            if (count == 1L) {
                return host
            } else if (count > 1) {
                val ultimate = host.lastIndexOf('.')
                val penultimate = host.substring(0, ultimate).lastIndexOf('.')
                return host.substring(penultimate + 1)
            }
            throw MalformedURLException(host)
        }

        /** Counts the number of occurrences of c in host.  */
        private fun count(host: String, c: Char): Long {
            return host.chars().filter(IntPredicate { ch: Int -> ch == c.code }).count()
        }

        /**
         * Return the bare domain (i.e. host without subdomain). If invalid, just returns the whole host string.
         * TODO: Test
         */
        fun URI.bareDomain(): String? {
            if (this.host.indexOf('.') == this.host.lastIndexOf('.')) {
                // If host has only zero or one '.', return host
                return this.host
            } else {
                // If host has subdomain
                return this.host.substringAfter('.')
            }
        }
    }
}
