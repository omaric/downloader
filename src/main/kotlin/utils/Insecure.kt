package utils

import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager


/** builds insecure clients  */
object Insecure {
    private val TRUST_ALL_CERTS: Array<TrustManager?> =
        arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate?>?, authType: String?) {
            }

            override fun checkServerTrusted(chain: Array<X509Certificate?>?, authType: String?) {
            }

            override fun getAcceptedIssuers(): Array<X509Certificate?> {
                return arrayOf<X509Certificate?>()
            }
        }
        ) as Array<TrustManager?>

    @get:Throws(Exception::class)
    val client: OkHttpClient
        get() {
            // Create ssl context
            val sslContext = SSLContext.getInstance("SSL")
            sslContext.init(null, TRUST_ALL_CERTS, SecureRandom())

            // Set SSL socket factory
            val newBuilder = OkHttpClient.Builder()
            newBuilder.sslSocketFactory(
                sslContext.getSocketFactory(),
                (Insecure.TRUST_ALL_CERTS[0] as javax.net.ssl.X509TrustManager?)!!
            )
            newBuilder.hostnameVerifier(HostnameVerifier { hostname: String?, session: SSLSession? -> true })
            return newBuilder.build()
        }
}
