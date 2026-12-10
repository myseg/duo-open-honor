package hu.aprofigyelo

import android.content.Context
import android.util.Log
import java.io.IOException
import java.net.UnknownHostException
import java.net.SocketTimeoutException

/** One check: download the page, filter by price, notify about listings new to the range. */
object Checker {

    private const val TAG = "AproFigyelo"
    private val lock = Any()

    @Volatile
    private var fetcher: AdFetcher? = null

    private fun fetcher(context: Context): AdFetcher =
        fetcher ?: synchronized(this) {
            fetcher ?: AdFetcher(PersistentCookieJar(PrefsCookieStorage(context.applicationContext)))
                .also { fetcher = it }
        }

    /** Runs one check; returns false if it failed (the error is stored in [AppState]). */
    fun run(context: Context): Boolean = synchronized(lock) {
        val settings = Settings(context)
        val state = AppState(context)
        state.setChecking(true)
        val now = System.currentTimeMillis()
        try {
            val html = fetcher(context).fetch(settings.url)
            val parsed = AdParser.parse(html, settings.url)
            if (!parsed.listFound) {
                throw IOException(
                    "Nem található hirdetéslista az oldalon. Ellenőrizd a címet, " +
                        "vagy megváltozott az oldal felépítése."
                )
            }
            val baseline = !state.baselineDone
            val outcome = AdMatcher.evaluate(
                parsed.ads, settings.minPrice, settings.maxPrice, state.knownIds, baseline,
                skipWanted = settings.skipWanted,
            )
            val newIds = outcome.newMatches.mapTo(HashSet()) { it.id }
            val firstSeen = state.matches.associate { it.ad.id to it.firstSeen }
            state.matches = outcome.matches.map { ad ->
                StoredAd(ad, if (ad.id in newIds) now else firstSeen[ad.id] ?: 0L)
            }
            state.knownIds = outcome.known
            state.baselineDone = true
            state.recordSuccess(now, parsed.ads.size)
            if (outcome.newMatches.isNotEmpty()) Notifier.notifyNewAds(context, outcome.newMatches)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Check failed", e)
            state.recordError(now, describe(e))
            false
        } finally {
            state.setChecking(false)
        }
    }

    private fun describe(e: Exception): String = when (e) {
        is UnknownHostException -> "Nincs internetkapcsolat (a szerver nem érhető el)."
        is SocketTimeoutException -> "Időtúllépés: a szerver nem válaszolt időben."
        else -> e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
    }

    private class PrefsCookieStorage(context: Context) : PersistentCookieJar.Storage {
        private val prefs = context.getSharedPreferences("cookies", Context.MODE_PRIVATE)
        override fun read(): String? = prefs.getString("jar", null)
        override fun write(value: String) {
            prefs.edit().putString("jar", value).apply()
        }
    }
}
