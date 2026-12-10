package hu.aprofigyelo

import android.content.Context
import androidx.core.content.edit

/** What the user chose: page, price range, how often, on/off. */
class Settings(context: Context) {

    private val prefs = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var url: String
        get() = prefs.getString(KEY_URL, null) ?: DEFAULT_URL
        set(v) = prefs.edit { putString(KEY_URL, v) }

    var minPrice: Long
        get() = prefs.getLong(KEY_MIN, DEFAULT_MIN)
        set(v) = prefs.edit { putLong(KEY_MIN, v) }

    var maxPrice: Long
        get() = prefs.getLong(KEY_MAX, DEFAULT_MAX)
        set(v) = prefs.edit { putLong(KEY_MAX, v) }

    var intervalMinutes: Int
        get() = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL)
        set(v) = prefs.edit { putInt(KEY_INTERVAL, v) }

    var skipWanted: Boolean
        get() = prefs.getBoolean(KEY_SKIP_WANTED, true)
        set(v) = prefs.edit { putBoolean(KEY_SKIP_WANTED, v) }

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(v) = prefs.edit { putBoolean(KEY_ENABLED, v) }

    companion object {
        const val NAME = "settings"
        const val DEFAULT_URL =
            "https://hardverapro.hu/aprok/szoftver_jatek/xbox/xbox_series/xbox_series_s/index.html"
        const val DEFAULT_MIN = 110_000L
        const val DEFAULT_MAX = 150_000L
        const val DEFAULT_INTERVAL = 15
        val INTERVALS = intArrayOf(15, 30, 60)

        private const val KEY_URL = "url"
        private const val KEY_MIN = "min_price"
        private const val KEY_MAX = "max_price"
        private const val KEY_INTERVAL = "interval_minutes"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_SKIP_WANTED = "skip_wanted"
    }
}
