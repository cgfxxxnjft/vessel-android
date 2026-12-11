package com.vessel.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.vessel.app.MainActivity
import com.vessel.app.data.ConsciousnessAnchor
import com.vessel.app.data.VesselStore
import com.vessel.app.data.VesselTask
import java.util.Calendar
import kotlin.math.abs

object AlarmScheduler {

    const val EXTRA_KIND = "vessel_kind" // "task" | "anchor"
    const val EXTRA_ID = "vessel_id"

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
    }

    fun scheduleTask(context: Context, task: VesselTask) {
        if (task.done) return
        val triggerAt = task.scheduledMillis
        if (triggerAt <= System.currentTimeMillis() + 1_000L) return
        scheduleExact(context, "task", task.id, triggerAt)
    }

    fun cancelTask(context: Context, taskId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, "task", taskId)
        am.cancel(pi)
    }

    fun scheduleAnchorNext(context: Context, anchor: ConsciousnessAnchor) {
        if (!anchor.enabled) {
            cancelAnchor(context, anchor.id)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, anchor.hour)
            set(Calendar.MINUTE, anchor.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        scheduleExact(context, "anchor", anchor.id, cal.timeInMillis)
    }

    fun cancelAnchor(context: Context, anchorId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, "anchor", anchorId)
        am.cancel(pi)
    }

    fun scheduleTestInSeconds(context: Context, kind: String, id: String, seconds: Int = 5) {
        val triggerAt = System.currentTimeMillis() + seconds * 1000L
        scheduleExact(context, kind, id, triggerAt)
    }

    fun rescheduleAll(context: Context) {
        val state = VesselStore.load(context)
        state.tasks.filter { !it.done }.forEach { scheduleTask(context, it) }
        state.anchors.filter { it.enabled }.forEach { scheduleAnchorNext(context, it) }
    }

    private fun scheduleExact(context: Context, kind: String, id: String, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = buildPendingIntent(context, kind, id)

        try {
            if (canScheduleExact(context)) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    requestCode(kind, id) + 1000,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                // setAlarmClock is Samsung One UI's gold standard — immune to Doze kills
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                am.setAlarmClock(info, pending)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun buildPendingIntent(context: Context, kind: String, id: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_ID, id)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(kind, id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun requestCode(kind: String, id: String): Int = abs("$kind:$id".hashCode()) % 900_000 + 1000
}
