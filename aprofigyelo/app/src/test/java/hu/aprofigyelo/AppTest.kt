package hu.aprofigyelo

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The Android side (screen, storage, notifications) running under Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun ad(id: String, price: Long, title: String, iced: Boolean = false) =
        Ad(id, title, "https://hardverapro.hu/apro/$id/friss.html", "%,d Ft".format(price).replace(',', ' '),
            price, "Szeged", "ma 12:56", false, iced)

    @Test
    fun screenShowsDefaultsAndStoredMatches() {
        AppState(context).apply {
            matches = listOf(
                StoredAd(ad("1", 125_000, "Új konzol"), System.currentTimeMillis()),
                StoredAd(ad("2", 140_000, "Jegelt konzol", iced = true), 0L),
            )
            recordSuccess(System.currentTimeMillis(), 97)
        }
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        assertEquals("110000", activity.findViewById<EditText>(R.id.min_price).text.toString())
        assertEquals("150000", activity.findViewById<EditText>(R.id.max_price).text.toString())
        assertEquals(Settings.DEFAULT_URL, activity.findViewById<EditText>(R.id.url).text.toString())

        val list = activity.findViewById<LinearLayout>(R.id.list)
        assertEquals(2, list.childCount)
        val first = list.getChildAt(0)
        assertEquals("125 000 Ft", first.findViewById<TextView>(R.id.price).text.toString())
        assertEquals("Új konzol", first.findViewById<TextView>(R.id.title).text.toString())
        assertTrue(first.findViewById<TextView>(R.id.badge_new).isShown)
        val second = list.getChildAt(1)
        assertTrue(second.findViewById<TextView>(R.id.meta).text.contains("jegelve"))

        val header = activity.findViewById<TextView>(R.id.list_header).text.toString()
        assertTrue(header, header.contains("2"))
        val status = activity.findViewById<TextView>(R.id.status).text.toString()
        assertTrue(status, status.contains("97"))
    }

    @Test
    fun invertedRangeIsNotSaved() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<EditText>(R.id.min_price).setText("200000")
        activity.findViewById<EditText>(R.id.max_price).setText("100000")
        activity.findViewById<Button>(R.id.save).performClick()
        assertEquals(Settings.DEFAULT_MIN, Settings(context).minPrice)
        assertEquals(Settings.DEFAULT_MAX, Settings(context).maxPrice)
    }

    @Test
    fun newRangeIsSavedAndWatchingRestarts() {
        AppState(context).baselineDone = true
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<EditText>(R.id.min_price).setText("100000")
        activity.findViewById<Button>(R.id.save).performClick()
        assertEquals(100_000L, Settings(context).minPrice)
        assertTrue(!AppState(context).baselineDone)
    }

    @Test
    fun notificationsForNewAds() {
        Notifier.notifyNewAds(context, listOf(ad("7841175", 129_000, "Xbox Series S 512GB")))
        val nm = shadowOf(context.getSystemService(NotificationManager::class.java))
        assertEquals(1, nm.allNotifications.size)
        val extras = nm.allNotifications[0].extras
        assertEquals("129 000 Ft · Xbox Series S 512GB", extras.getCharSequence("android.title").toString())
    }

    @Test
    fun manyNewAdsBecomeOneSummary() {
        Notifier.notifyNewAds(context, (1..8).map { ad("$it", 120_000L + it, "Konzol $it") })
        val nm = shadowOf(context.getSystemService(NotificationManager::class.java))
        assertEquals(1, nm.allNotifications.size)
    }

    /** Full check against the real site: APROFIGYELO_LIVE=1 */
    @Test
    fun liveCheckThenNotifyOnNewListing() {
        assumeTrue(System.getenv("APROFIGYELO_LIVE") == "1")
        val nm = shadowOf(context.getSystemService(NotificationManager::class.java))

        // First check: records silently.
        assertTrue(AppState(context).lastError ?: "", Checker.run(context))
        val state = AppState(context)
        assertTrue(state.baselineDone)
        assertTrue(state.matches.isNotEmpty())
        assertEquals(0, nm.allNotifications.size)
        println("Live: ${state.lastTotal} listings, ${state.matches.size} in range")

        // Pretend one of them was not there before: the next check must notify about exactly that one.
        val target = state.matches.first { !it.ad.iced }.ad
        state.knownIds = state.knownIds - target.id
        assertTrue(Checker.run(context))
        assertEquals(1, nm.allNotifications.size)
        val title = nm.allNotifications[0].extras.getCharSequence("android.title").toString()
        println("Notification: $title")
        assertTrue(title.contains(target.title))

        // Third check: nothing new.
        assertTrue(Checker.run(context))
        assertEquals(1, nm.allNotifications.size)

        // The screen shows what was found.
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertEquals(state.matches.size, activity.findViewById<LinearLayout>(R.id.list).childCount)
    }
}
