package hu.aprofigyelo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {

    private const val CHANNEL_NEW = "new_ads"
    private const val GROUP = "hu.aprofigyelo.NEW_ADS"
    private const val SUMMARY_ID = 1
    /** Above this many at once, a single summary instead of one notification each. */
    private const val MAX_INDIVIDUAL = 5

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_NEW) != null) return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_NEW,
                context.getString(R.string.channel_new_ads),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = context.getString(R.string.channel_new_ads_desc) }
        )
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun notifyNewAds(context: Context, ads: List<Ad>) {
        if (ads.isEmpty() || !canNotify(context)) return
        ensureChannel(context)
        val nm = NotificationManagerCompat.from(context)
        try {
            if (ads.size > MAX_INDIVIDUAL) {
                nm.notify(SUMMARY_ID, summary(context, ads, grouped = false))
                return
            }
            for (ad in ads) {
                val n = NotificationCompat.Builder(context, CHANNEL_NEW)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("${ad.priceText} · ${ad.title}")
                    .setContentText(meta(ad))
                    .setStyle(NotificationCompat.BigTextStyle().bigText("${ad.title}\n${meta(ad)}"))
                    .setContentIntent(openAd(context, ad))
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setGroup(GROUP)
                    .build()
                nm.notify(notificationId(ad), n)
            }
            if (ads.size > 1) nm.notify(SUMMARY_ID, summary(context, ads, grouped = true))
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }

    private fun summary(context: Context, ads: List<Ad>, grouped: Boolean) =
        NotificationCompat.Builder(context, CHANNEL_NEW)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_summary_title, ads.size))
            .setContentText(ads.joinToString(", ") { it.priceText })
            .setStyle(
                NotificationCompat.InboxStyle().also { style ->
                    ads.take(7).forEach { style.addLine("${it.priceText} · ${it.title}") }
                }
            )
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP)
            .setGroupSummary(grouped)
            .build()

    private fun meta(ad: Ad) = listOf(ad.city, ad.time).filter { it.isNotBlank() }.joinToString(" · ")

    private fun notificationId(ad: Ad): Int = ad.id.toIntOrNull() ?: ad.id.hashCode()

    private fun openAd(context: Context, ad: Ad): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ad.url))
        return PendingIntent.getActivity(
            context, notificationId(ad), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
