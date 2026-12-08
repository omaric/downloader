package utils

import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.io.Reader
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.Paths
import java.util.logging.Level
import java.util.logging.Logger

/** Opens HTTP resources, saving cookies. Also some methods open file resources.  */
object ResourceOpener {
    @Volatile
    private var client: OkHttpClient = createClient(rejectInvalidCerts = false)
    @Volatile
    var terminateSsl: Boolean = false
        private set

    fun configure(rejectInvalidCerts: Boolean, terminateSsl: Boolean) {
        client = createClient(rejectInvalidCerts)
        this.terminateSsl = terminateSsl
    }

    /** Gets a GET Internet Response using OkHttp. Response and body guaranteed not to be null.  */
    @Throws(IOException::class)
    fun getInternetResource(url: String): Response {
        return getInternetResource(url, false)
    }

    /**
     * Gets Internet Response using OkHttp. Response and body guaranteed not to be null. All
     * HTTP traffic must go through this method.
     */
    @Throws(IOException::class)
    fun getInternetResource(url: String, headRequest: Boolean): Response {
        val builder: Request.Builder = Request.Builder().url(url)
        val request: Request = if (headRequest) builder.head().build() else builder.build()
        return client.newCall(request).execute() // don't close yet.
    }

    /** Gets a reader to a file.  */
    @Throws(IOException::class)
    fun getFileReader(fileUri: String): BufferedReader {
        val filePath: Path = try {
            Paths.get(fileUri)
        } catch (e: Exception) { // if bad path
            throw IllegalArgumentException(fileUri + "is an invalid path.", e)
        }
        if (!Files.exists(filePath)) {
            throw NoSuchFileException(fileUri)
        }
        return Files.newBufferedReader(filePath)
    }

    /**
     * Returns an HtmlReader connected to a URL. URL should be absolute. URL can be a file. Caller must
     * close HtmlReader.
     */
    @Throws(IOException::class)
    fun getReaderForLink(absoluteUri: String): HtmlReader {
        val reader: Reader = if (absoluteUri.startsWith("file:///")) {
            val path = absoluteUri.substring(8)
            getFileReader(path)
        } else {
            getInternetResource(absoluteUri).body.charStream()
        }
        return HtmlReader(reader)
    }

    /**
     * Gets the length of the content at uri. uri must be an http url. If the length can't be found in
     * a HEAD request, this downloads the object and measures its length. This could cause an OOM for
     * very large objects.
     */
    @Throws(IOException::class)
    fun getContentLength(uri: String): Long {
        require(!uri.startsWith("file:///")) { "Can't get filesize of local files." }
        getInternetResource(uri, true).use { response ->
            // never null
            val len: String = response.header("Content-Length", "-1")!!
            return if (len == "-1") {
                downloadToGetLength(uri)
            } else {
                len.toLong()
            }
        }
    }

    /** Downloads the resource as bytes and returns byte length. If resource is too large, could
     * OOM.  */
    @Throws(IOException::class)
    private fun downloadToGetLength(uri: String): Long {
        getInternetResource(uri).use { response -> return response.body.bytes().size.toLong() }
    }

    /**
     * Get an InternetResource, which is basically a connection to a URL. InternetResource must be
     * closed after using. Used only by Downloader.
     */
    @Throws(IOException::class)
    fun getConnection(urlString: String): InternetResource {
        require(!urlString.startsWith("file:///")) { "Can't download local files." }
        val response: Response = getInternetResource(urlString)
        return InternetResource(
            urlString,
            response.body.byteStream(),
            response.header("Content-Length", "-1")!!.toLong(),
            response.header("Content-Type")
        )
    }

    /** Closes a resource quietly, logging failures because they can leave files incomplete. */
    fun closeQuietly(c: Closeable?) {
        if (c != null) {
            try {
                c.close()
            } catch (_: IOException) {
                Logger.getLogger(ResourceOpener::class.java.getName())
                    .log(Level.INFO, "Error closing {0}", c)
            }
        }
    }

    private fun createClient(rejectInvalidCerts: Boolean): OkHttpClient {
        val cookieJar: CookieJar = PersistentCookieStore()
        return if (rejectInvalidCerts) {
            OkHttpClient.Builder().cookieJar(cookieJar).build()
        } else {
            try {
                InsecureClient.getClient().newBuilder().cookieJar(cookieJar).build()
            } catch (e: Exception) {
                throw RuntimeException(e)
            }
        }
    }
}