package hu.aprofigyelo

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersistentCookieJarTest {

    private class Memory : PersistentCookieJar.Storage {
        var value: String? = null
        override fun read() = value
        override fun write(value: String) {
            this.value = value
        }
    }

    private val site = "https://hardverapro.hu/aprok/index.html".toHttpUrl()
    private val future = System.currentTimeMillis() + 86_400_000L

    private fun cookie(name: String, value: String, expires: Long = future) = Cookie.Builder()
        .name(name).value(value).domain("hardverapro.hu").path("/").expiresAt(expires).secure().httpOnly()
        .build()

    @Test
    fun cookiesSurviveRestart() {
        val storage = Memory()
        PersistentCookieJar(storage).saveFromResponse(site, listOf(cookie("sid", "abc"), cookie("vid", "def")))

        val restored = PersistentCookieJar(storage).loadForRequest(site)
        assertEquals(mapOf("sid" to "abc", "vid" to "def"), restored.associate { it.name to it.value })
    }

    @Test
    fun expiredCookieDeletesStoredOne() {
        val storage = Memory()
        val jar = PersistentCookieJar(storage)
        jar.saveFromResponse(site, listOf(cookie("_tc", "1")))
        jar.saveFromResponse(site, listOf(cookie("_tc", "", expires = 1_000L)))
        assertTrue(jar.loadForRequest(site).isEmpty())
        assertTrue(PersistentCookieJar(storage).loadForRequest(site).isEmpty())
    }

    @Test
    fun cookiesOnlyGoToTheirDomain() {
        val jar = PersistentCookieJar(Memory())
        jar.saveFromResponse(site, listOf(cookie("sid", "abc")))
        assertTrue(jar.loadForRequest("https://example.com/".toHttpUrl()).isEmpty())
    }
}
