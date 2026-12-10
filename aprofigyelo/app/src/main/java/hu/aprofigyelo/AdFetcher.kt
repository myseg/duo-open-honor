package hu.aprofigyelo

import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Downloads a category page, following the site's cookie/visitor-id redirects. */
class AdFetcher(cookieJar: CookieJar) {

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    fun fetch(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "hu-HU,hu;q=0.9")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("A szerver hibát adott: HTTP ${response.code}")
            return response.body?.string() ?: throw IOException("Üres válasz érkezett")
        }
    }

    companion object {
        const val USER_AGENT = "AproFigyelo/1.0 (Android)"
    }
}
