package com.vmtt.podsfake.data
import com.vmtt.podsfake.i18n.tr

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.activities.MainActivity

/**
 * Posts short-lived "live alert" notifications that ColorOS surfaces in the
 * Fluid Cloud capsule (and stock Android 16+ as Live Updates).
 *
 * ColorOS has no public API for its capsule: the supported route is the
 * Android 16 promoted-ongoing notification (`setRequestPromotedOngoing`),
 * which ColorOS maps onto Fluid Cloud. We also set the Oplus-specific extras
 * other apps use, harmlessly ignored elsewhere. The notification uses one
 * fixed id so rapid events update in place instead of stacking, and it
 * auto-dismisses after a few seconds so nothing lingers in the shade.
 */
object LiveAlertNotifier {
    private const val TAG = "LiveAlertNotifier"
    private const val CHANNEL_ID = "pods_live_alert"
    private const val NOTIFICATION_ID = 0x504F4453 // "PODS"
    private const val TIMEOUT_MS = 4_000L

    fun showConnected(context: Context, deviceName: String, batteryText: String) {
        show(
            context = context,
            title = tr(R.string.ui_5b725eaa0f, deviceName),
            text = batteryText,
            shortText = batteryText.ifBlank { tr(R.string.ui_5c4300f96b) }
        )
    }

    fun showListeningMode(context: Context, modeName: String) {
        show(
            context = context,
            title = tr(R.string.ui_1ed69b8b50),
            text = modeName,
            shortText = modeName
        )
    }

    fun modeName(modeByte: Int): String? = when (modeByte) {
        1 -> tr(R.string.ui_e149b2f3ed)
        2 -> tr(R.string.ui_2d659eeb2d)
        3 -> tr(R.string.ui_5041cc9b46)
        4 -> tr(R.string.ui_addcd1e61e)
        else -> null
    }

    private fun show(context: Context, title: String, text: String, shortText: String) {
        try {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        tr(R.string.ui_b3c742c662),
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = tr(R.string.ui_e07663d999)
                        setSound(null, null)
                        enableVibration(false)
                    }
                )
            }

            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_adaptive)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setTimeoutAfter(TIMEOUT_MS)
                .setAutoCancel(true)

            if (Build.VERSION.SDK_INT >= 36) {
                // Android 16 Live Updates: this is what ColorOS promotes
                // into the Fluid Cloud capsule.
                builder.setRequestPromotedOngoing(true)
                builder.setShortCriticalText(shortText.take(20))
            }

            val notification = builder.build()
            // Oplus/ColorOS live-alert hints; ignored on other ROMs.
            notification.extras.putBoolean("oplus_live_alert", true)
            notification.extras.putBoolean("android.live_update", true)

            manager.notify(NOTIFICATION_ID, notification)
            Log.i(TAG, "live alert shown: $title / $text")
        } catch (e: Exception) {
            Log.w(TAG, "failed to show live alert", e)
        }
    }
}
