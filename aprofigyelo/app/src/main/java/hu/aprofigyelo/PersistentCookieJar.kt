package hu.aprofigyelo

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Cookie jar that survives app restarts.
 *
 * HardverApró sends a first visit through a short redirect chain (a cookie
 * test, then its login server hands out a visitor id). Keeping those cookies
 * means later checks are a single request instead of five.
 */
class PersistentCookieJar(private val storage: Storage) : CookieJar {

    interface Storage {
        fun read(): String?
        fun write(value: String)
    }

    private val cookies = mutableListOf<Cookie>()
    private var loaded = false

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        ensureLoaded()
        val now = System.currentTimeMillis()
        for (c in cookies) {
            this.cookies.removeAll { it.sameAs(c) }
            if (c.expiresAt > now) this.cookies += c
        }
        persist()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        ensureLoaded()
        val now = System.currentTimeMillis()
        if (cookies.removeAll { it.expiresAt <= now }) persist()
        return cookies.filter { it.matches(url) }
    }

    @Synchronized
    fun clear() {
        cookies.clear()
        loaded = true
        persist()
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        storage.read()?.lineSequence()?.forEach { line ->
            val tab = line.indexOf('\t')
            if (tab <= 0) return@forEach
            val url = "https://${line.substring(0, tab)}/".toHttpUrlOrNull() ?: return@forEach
            Cookie.parse(url, line.substring(tab + 1))?.let { cookies += it }
        }
    }

    private fun persist() {
        storage.write(
            cookies.filter { it.persistent }
                .joinToString("\n") { "${it.domain}\t$it" }
        )
    }

    private fun Cookie.sameAs(other: Cookie) =
        name == other.name && domain == other.domain && path == other.path && hostOnly == other.hostOnly
}
