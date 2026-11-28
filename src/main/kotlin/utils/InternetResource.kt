package utils


import java.io.Closeable
import java.io.IOException
import java.io.InputStream

/** Represents an HTML connection to a resource.  */
class InternetResource(
    val url: String,
    val inputStream: InputStream,
    val contentLength: Long,
    val contentType: String?
) : Closeable {
    /**
     * Closes this stream and releases any system resources associated with it. If the stream is
     * already closed then invoking this method has no effect.
     *
     *
     *  As noted in [AutoCloseable.close], cases where the
     * close may fail require careful attention. It is strongly advised to relinquish the underlying
     * resources and to internally
     * *mark* the `Closeable` as closed, prior to throwing
     * the `IOException`.
     * @throws IOException if an I/O error occurs
     */
    @Throws(IOException::class)
    override fun close() {
        ResourceOpener.closeQuietly(inputStream)
    }
}
