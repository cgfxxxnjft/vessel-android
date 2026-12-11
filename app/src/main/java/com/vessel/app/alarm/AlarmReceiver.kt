package com.vessel.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.vessel.app.R
import com.vessel.app.data.VesselStore
import com.vessel.app.ui.PopupActivity

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_STRONG = "vessel_strong_alarms_v1"
        const val CHANNEL_GENTLE = "vessel_gentle_anchors_v1"

        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val strongChannel = NotificationChannel(
                CHANNEL_STRONG,
                "VESSEL Strong Full-Screen Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen takeover alerts for Boss Battles and 5-Min Quests"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                enableVibration(true)
                // PopupActivity manages clean alarm audio so it stops immediately on button tap
                setSound(null, null)
            }

            val gentleChannel = NotificationChannel(
                CHANNEL_GENTLE,
                "VESSEL Gentle Consciousness Anchors",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Calm morning intentions and Kabbalah restriction awareness hits"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(false)
                setSound(null, null)
            }

            nm.createNotificationChannel(strongChannel)
            nm.createNotificationChannel(gentleChannel)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(AlarmScheduler.EXTRA_KIND) ?: return
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ID) ?: return

        ensureChannels(context)
        val state = VesselStore.load(context)

        val title: String
        val body: String
        val isGentle: Boolean

        if (kind == "task") {
            val task = state.tasks.firstOrNull { it.id == id && !it.done } ?: return
            title = if (task.type == "boss") "VESSEL · Priority Focus" else "VESSEL · 5-Min Quest"
            body = task.title
            isGentle = state.quietMode || task.alertStyle == "gentle"
        } else {
            val anchor = state.anchors.firstOrNull { it.id == id && it.enabled } ?: return
            title = "VESSEL · ${anchor.label}"
            body = anchor.prompt
            isGentle = state.quietMode || anchor.alertStyle == "gentle"
            // Schedule tomorrow's daily recurrence right away
            AlarmScheduler.scheduleAnchorNext(context, anchor)
        }

        // Briefly wake the screen so full-screen intent pops cleanly
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wakeLock = pm.newWakeLock(
            PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
            "vessel:popup_wake"
        )
        try {
            wakeLock.acquire(8_000L)
        } catch (_: Exception) {}

        val popupIntent = Intent(context, PopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_KIND, kind)
            putExtra(AlarmScheduler.EXTRA_ID, id)
        }

        val notifId = AlarmScheduler.requestCode(kind, id)
        val fullScreenPending = PendingIntent.getActivity(
            context,
            notifId,
            popupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            context,
            if (isGentle) CHANNEL_GENTLE else CHANNEL_STRONG
        )
            .setSmallIcon(R.drawable.ic_vessel_notif)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isGentle) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(!isGentle)
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            nm.notify(notifId, notification)
        } catch (_: SecurityException) {}

        // When screen is unlocked (e.g., mid-scroll) and Appear on Top is granted, hijack immediately
        if (Settings.canDrawOverlays(context)) {
            try {
                context.startActivity(popupIntent)
            } catch (_: Exception) {}
        }
    }
}
