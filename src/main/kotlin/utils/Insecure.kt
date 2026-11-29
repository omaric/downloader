package utils

import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/** Insecure client builder. */
object Insecure {
    private val TRUST_ALL_CERTS: Array<TrustManager> = arrayOf(object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate?>?, authType: String?) {
        }

        override fun checkServerTrusted(chain: Array<X509Certificate?>?, authType: String?) {
        }

        override fun getAcceptedIssuers(): Array<X509Certificate?> {
            return arrayOf()
        }
    })

    /** Build insecure client to trust all certs. Otherwise we'd need to do cryptography. */
    @Throws(Exception::class)
    fun getClient(): OkHttpClient {
        // Create ssl context
        val sslContext = SSLContext.getInstance("SSL")
        sslContext.init(null, TRUST_ALL_CERTS, SecureRandom())

        // Set SSL socket factory
        val newBuilder = OkHttpClient.Builder()
        newBuilder.sslSocketFactory(
            sslContext.socketFactory,
            (TRUST_ALL_CERTS[0] as X509TrustManager?)!!
        )
        newBuilder.hostnameVerifier { _: String?, _: SSLSession? -> true }
        return newBuilder.build()
    }
}
