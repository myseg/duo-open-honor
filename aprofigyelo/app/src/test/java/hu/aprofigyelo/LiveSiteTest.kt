package hu.aprofigyelo

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Hits the real site, so it only runs when asked:
 *   APROFIGYELO_LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveSiteTest*'
 */
class LiveSiteTest {

    @Test
    fun fetchesAndParsesTheRealPage() {
        assumeTrue(System.getenv("APROFIGYELO_LIVE") == "1")

        val storage = object : PersistentCookieJar.Storage {
            var value: String? = null
            override fun read() = value
            override fun write(value: String) {
                this.value = value
            }
        }
        val url = Settings.DEFAULT_URL

        // First request goes through the cookie / visitor-id redirects.
        val first = AdParser.parse(AdFetcher(PersistentCookieJar(storage)).fetch(url), url)
        assertTrue("no listing block", first.listFound)
        assertTrue("no listings parsed", first.ads.isNotEmpty())
        assertTrue("cookies were not stored", !storage.value.isNullOrBlank())

        // A fresh client with the stored cookies (as after an app restart).
        val second = AdParser.parse(AdFetcher(PersistentCookieJar(storage)).fetch(url), url)
        assertTrue(second.ads.isNotEmpty())

        val priced = first.ads.count { it.price != null }
        val matches = first.ads.filter { AdMatcher.inRange(it, Settings.DEFAULT_MIN, Settings.DEFAULT_MAX) }
        println("Listings: ${first.ads.size}, with Ft price: $priced, in range: ${matches.size}")
        matches.forEach { println("  ${it.id}  ${it.priceText}  ${it.title}  [${it.city} · ${it.time}]  ${it.url}") }
        assertTrue(priced > 0)
        assertTrue(first.ads.all { it.url.startsWith("https://hardverapro.hu/") && it.title.isNotBlank() })
    }
}
