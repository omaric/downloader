package utils

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class PersistentCookieStore : CookieJar {
    private val map = HashMap<HttpUrl, MutableList<Cookie>?>()

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val baseUrl = hostAndSchemeOnly(url)
        val list = map[baseUrl] ?: return listOf()
        return list
    }

    /** Saves cookies for a URL, making sure to set the path. Overwrites existing.  */
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        // TODO test this
        val baseUrl = hostAndSchemeOnly(url)
        val newList: MutableList<Cookie> = mutableListOf()
        for (c in cookies) {
            val newCookie = cloneSlashPath(c)
            newList.add(newCookie)
        }
        map[baseUrl] = newList
    }

    /** Gets the host and scheme only of a URL.  */
    private fun hostAndSchemeOnly(httpUrl: HttpUrl): HttpUrl {
        return httpUrl.newBuilder()
            .scheme(httpUrl.scheme)
            .host(httpUrl.host)
            .encodedPath("/")
            .build()
    }

    /** Clones a cookie but sets the path to "/".  */
    private fun cloneSlashPath(c: Cookie): Cookie {
        val cBuild = Cookie.Builder()
        cBuild.name(c.name)
        cBuild.value(c.value)
        cBuild.expiresAt(c.expiresAt)
        if (c.hostOnly) {
            cBuild.hostOnlyDomain(c.domain)
        } else {
            cBuild.domain(c.domain)
        }
        cBuild.path("/")
        if (c.secure) cBuild.secure()
        if (c.httpOnly) cBuild.httpOnly()
        return cBuild.build()
    }
}
