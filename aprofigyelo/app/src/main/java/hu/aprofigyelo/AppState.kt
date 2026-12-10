package hu.aprofigyelo

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** A listing currently in range, with when the app first saw it there (0 = it was already up when watching started). */
data class StoredAd(val ad: Ad, val firstSeen: Long)

/** What the checks found: results, known ids, last check time, errors. */
class AppState(context: Context) {

    private val prefs = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var knownIds: List<String>
        get() = prefs.getString(KEY_KNOWN, "").orEmpty().split(',').filter { it.isNotEmpty() }
        set(v) = prefs.edit { putString(KEY_KNOWN, v.joinToString(",")) }

    var baselineDone: Boolean
        get() = prefs.getBoolean(KEY_BASELINE, false)
        set(v) = prefs.edit { putBoolean(KEY_BASELINE, v) }

    val lastCheck: Long get() = prefs.getLong(KEY_LAST_CHECK, 0L)
    val lastTotal: Int get() = prefs.getInt(KEY_LAST_TOTAL, 0)
    val lastError: String? get() = prefs.getString(KEY_LAST_ERROR, null)
    /** True while a check runs; times out so a check killed mid-way does not stick. */
    val checking: Boolean
        get() {
            val since = prefs.getLong(KEY_CHECKING, 0L)
            return since > 0 && System.currentTimeMillis() - since < 2 * 60_000L
        }

    fun setChecking(v: Boolean) = prefs.edit {
        putLong(KEY_CHECKING, if (v) System.currentTimeMillis() else 0L)
    }

    fun recordSuccess(time: Long, total: Int) = prefs.edit {
        putLong(KEY_LAST_CHECK, time)
        putInt(KEY_LAST_TOTAL, total)
        remove(KEY_LAST_ERROR)
    }

    fun recordError(time: Long, message: String) = prefs.edit {
        putLong(KEY_LAST_CHECK, time)
        putString(KEY_LAST_ERROR, message)
    }

    /** Start over silently: the next check records what is in range without notifying. */
    fun resetBaseline() = prefs.edit {
        putBoolean(KEY_BASELINE, false)
        remove(KEY_KNOWN)
        remove(KEY_MATCHES)
        remove(KEY_LAST_ERROR)
        putLong(KEY_LAST_CHECK, 0L)
        putInt(KEY_LAST_TOTAL, 0)
    }

    var matches: List<StoredAd>
        get() {
            val json = prefs.getString(KEY_MATCHES, null) ?: return emptyList()
            return try {
                val arr = JSONArray(json)
                List(arr.length()) { i -> fromJson(arr.getJSONObject(i)) }
            } catch (e: Exception) {
                emptyList()
            }
        }
        set(v) {
            val arr = JSONArray()
            v.forEach { arr.put(toJson(it)) }
            prefs.edit { putString(KEY_MATCHES, arr.toString()) }
        }

    private fun toJson(s: StoredAd) = JSONObject().apply {
        put("id", s.ad.id)
        put("title", s.ad.title)
        put("url", s.ad.url)
        put("priceText", s.ad.priceText)
        put("price", s.ad.price ?: -1L)
        put("city", s.ad.city)
        put("time", s.ad.time)
        put("featured", s.ad.featured)
        put("iced", s.ad.iced)
        put("firstSeen", s.firstSeen)
    }

    private fun fromJson(o: JSONObject) = StoredAd(
        ad = Ad(
            id = o.getString("id"),
            title = o.optString("title"),
            url = o.optString("url"),
            priceText = o.optString("priceText"),
            price = o.optLong("price", -1L).takeIf { it >= 0 },
            city = o.optString("city"),
            time = o.optString("time"),
            featured = o.optBoolean("featured"),
            iced = o.optBoolean("iced"),
        ),
        firstSeen = o.optLong("firstSeen", 0L),
    )

    companion object {
        const val NAME = "state"
        private const val KEY_KNOWN = "known_ids"
        private const val KEY_BASELINE = "baseline_done"
        private const val KEY_LAST_CHECK = "last_check"
        private const val KEY_LAST_TOTAL = "last_total"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_CHECKING = "checking_since"
        private const val KEY_MATCHES = "matches"
    }
}
