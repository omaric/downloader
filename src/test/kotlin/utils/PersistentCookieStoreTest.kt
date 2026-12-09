package utils

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PersistentCookieStoreTest {
    @Test
    fun `loadForRequest returns no cookies before saving`() {
        val store = PersistentCookieStore()

        assertEquals(emptyList<Cookie>(), store.loadForRequest("https://example.com/page".toHttpUrl()))
    }

    @Test
    fun `saveFromResponse stores cookies for the same host and scheme`() {
        val store = PersistentCookieStore()
        val url = "https://example.com/response".toHttpUrl()
        val cookie = Cookie.Builder()
            .name("session")
            .value("abc123")
            .hostOnlyDomain("example.com")
            .path("/response")
            .build()

        store.saveFromResponse(url, listOf(cookie))

        val loaded = store.loadForRequest("https://example.com/another/path".toHttpUrl())
        assertEquals(1, loaded.size)
        assertEquals("session", loaded.single().name)
        assertEquals("abc123", loaded.single().value)
        assertEquals("/", loaded.single().path)
        assertEquals(emptyList<Cookie>(), store.loadForRequest("https://sample.com/".toHttpUrl()))
    }
}
