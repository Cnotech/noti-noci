package com.lurenjia534.notificationnotification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.content.edit
import java.time.Instant
import java.time.ZoneId

private const val ACTION_REFRESH_NOTIFICATION = "com.cnotech.notinoci.action.REFRESH_NOTIFICATION"
private const val EXTRA_SCHEDULED_ELAPSED = "scheduledElapsed"
private const val NEXT_REFRESH_AT_KEY = "nextNotificationRefreshAt"
private const val NEXT_REFRESH_ELAPSED_KEY = "nextNotificationRefreshElapsed"
private const val ALARM_CLOCK_REFRESH_KEY = "notificationRefreshAlarmClock"

// Keep the existing receiver name so alarms from older versions can be canceled on upgrade.
internal class DailyNotificationRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH_NOTIFICATION -> refresh(context, intent)
            Intent.ACTION_BOOT_COMPLETED -> restoreNotificationRefresh(context)
            Intent.ACTION_MY_PACKAGE_REPLACED -> restoreNotificationRefresh(context, replaceExisting = true)
            Intent.ACTION_TIME_CHANGED -> {
                val preferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
                if (preferences.getBoolean(ALARM_CLOCK_REFRESH_KEY, false) &&
                    refreshPendingIntent(context, PendingIntent.FLAG_NO_CREATE) != null
                ) {
                    restoreNotificationRefresh(context, replaceExisting = true)
                }
            }
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                restoreNotificationRefresh(context)
        }
    }

    private fun refresh(context: Context, intent: Intent) {
        val preferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
        val scheduledElapsed = intent.getLongExtra(EXTRA_SCHEDULED_ELAPSED, Long.MIN_VALUE)
        // Ignore callbacks for a refresh superseded by submitting or clearing the note.
        if (scheduledElapsed == Long.MIN_VALUE ||
            scheduledElapsed != preferences.getLong(NEXT_REFRESH_ELAPSED_KEY, Long.MIN_VALUE)
        ) {
            return
        }

        // A wall-clock change can deliver an RTC alarm before the elapsed hour is up.
        if (SystemClock.elapsedRealtime() < scheduledElapsed) {
            armNotificationRefresh(context, scheduledElapsed)
            return
        }
        val source = if (preferences.getBoolean(ALARM_CLOCK_REFRESH_KEY, false)) {
            "收到系统闹钟回调"
        } else {
            "收到定时刷新闹钟"
        }
        refreshNotification(
            context,
            preferences.getLong(NEXT_REFRESH_AT_KEY, 0L),
            scheduledElapsed,
            source,
        )
    }
}

private fun refreshNotification(context: Context, scheduledAt: Long, scheduledElapsed: Long, source: String) {
    val delaySeconds = (SystemClock.elapsedRealtime() - scheduledElapsed).coerceAtLeast(0L) / 1_000
    scheduleNotificationRefresh(context)
    NotificationLog(context).record(
        "$source，原定 ${formatRefreshTime(scheduledAt)}，延迟 $delaySeconds 秒",
    )
    postSavedNotification(context, "定时撤回并重发", cancelBeforePosting = true)
}

internal fun nextNotificationRefreshAt(now: Long): Long = now + AlarmManager.INTERVAL_HOUR

// Convert the persisted wall-clock deadline to elapsed time when (re)arming the alarm.
internal fun notificationRefreshElapsedDeadline(scheduledAt: Long, now: Long, elapsedNow: Long): Long =
    elapsedNow + (scheduledAt - now).coerceAtMost(AlarmManager.INTERVAL_HOUR)

internal fun notificationRefreshWallDeadline(scheduledElapsed: Long, now: Long, elapsedNow: Long): Long =
    now + (scheduledElapsed - elapsedNow)

internal fun canScheduleExactNotificationRefresh(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal fun restoreNotificationRefresh(
    context: Context,
    replaceExisting: Boolean = false,
    refreshIfOverdue: Boolean = false,
) {
    val preferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    if (!preferences.contains(TITLE_KEY)) return
    val hasPendingRefresh = refreshPendingIntent(context, PendingIntent.FLAG_NO_CREATE) != null
    val savedDeadline = preferences.getLong(NEXT_REFRESH_AT_KEY, 0L)
    val elapsedNow = SystemClock.elapsedRealtime()
    val now = System.currentTimeMillis()
    val deadline = if (savedDeadline == 0L) nextNotificationRefreshAt(now) else savedDeadline
    val scheduledElapsed = if (hasPendingRefresh) {
        preferences.getLong(NEXT_REFRESH_ELAPSED_KEY, Long.MIN_VALUE)
    } else {
        Long.MIN_VALUE
    }
    val elapsedDeadline = if (scheduledElapsed == Long.MIN_VALUE) {
        notificationRefreshElapsedDeadline(deadline, now, elapsedNow)
    } else {
        scheduledElapsed
    }
    if (refreshIfOverdue && elapsedDeadline <= elapsedNow) {
        // Rearming before posting also invalidates a broadcast that was already queued.
        refreshNotification(context, deadline, elapsedDeadline, "打开应用时补做逾期刷新")
        return
    }
    if (!replaceExisting && hasPendingRefresh && scheduledElapsed != Long.MIN_VALUE &&
        preferences.getBoolean(ALARM_CLOCK_REFRESH_KEY, false) == canScheduleExactNotificationRefresh(context)
    ) {
        return
    }

    val legacyAlarm = PendingIntent.getBroadcast(
        context, 0, refreshIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
    )
    if (legacyAlarm != null) {
        context.getSystemService(AlarmManager::class.java).cancel(legacyAlarm)
        legacyAlarm.cancel()
    }

    val alarmClock = armNotificationRefresh(context, elapsedDeadline)
    val alarmMode = if (alarmClock) "系统闹钟" else "非精确闹钟"
    val restoredDeadline = notificationRefreshWallDeadline(elapsedDeadline, now, elapsedNow)
    NotificationLog(context).record("已通过${alarmMode}恢复定时刷新，预计 ${formatRefreshTime(restoredDeadline)}")
}

internal fun scheduleNotificationRefresh(context: Context) {
    armNotificationRefresh(context, nextNotificationRefreshAt(SystemClock.elapsedRealtime()))
}

private fun armNotificationRefresh(context: Context, scheduledElapsed: Long): Boolean {
    val operation = refreshPendingIntent(
        context,
        PendingIntent.FLAG_CANCEL_CURRENT,
        refreshIntent(context).putExtra(EXTRA_SCHEDULED_ELAPSED, scheduledElapsed),
    ) ?: return false
    val alarm = context.getSystemService(AlarmManager::class.java)
    val elapsedNow = SystemClock.elapsedRealtime()
    val now = System.currentTimeMillis()
    val deadline = notificationRefreshWallDeadline(scheduledElapsed, now, elapsedNow)
    val details = if (canScheduleExactNotificationRefresh(context)) refreshAlarmClockDetails(context) else null
    var alarmClock = details != null
    if (details != null) {
        try {
            val clockInfo = AlarmManager.AlarmClockInfo(deadline.coerceAtLeast(now), details)
            alarm.setAlarmClock(clockInfo, operation)
        } catch (_: SecurityException) {
            // The permission can be revoked between checking and scheduling.
            alarmClock = false
        }
    }
    if (!alarmClock) {
        alarm.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            scheduledElapsed.coerceAtLeast(elapsedNow),
            operation,
        )
    }
    context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE).edit {
        putLong(NEXT_REFRESH_AT_KEY, deadline)
        putLong(NEXT_REFRESH_ELAPSED_KEY, scheduledElapsed)
        putBoolean(ALARM_CLOCK_REFRESH_KEY, alarmClock)
    }
    return alarmClock
}

internal fun cancelNotificationRefresh(context: Context) {
    val operation = refreshPendingIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
    context.getSystemService(AlarmManager::class.java).cancel(operation)
    operation.cancel()
    NotificationLog(context).record("已取消定时刷新闹钟")
}

private fun refreshIntent(context: Context): Intent =
    Intent(context, DailyNotificationRefreshReceiver::class.java).setAction(ACTION_REFRESH_NOTIFICATION)

private fun refreshAlarmClockDetails(context: Context): PendingIntent? =
    PendingIntent.getActivity(
        context,
        1,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE,
    )

private fun refreshPendingIntent(context: Context, flags: Int, intent: Intent = refreshIntent(context)): PendingIntent? =
    PendingIntent.getBroadcast(
        context,
        0,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT or flags,
    )

private fun formatRefreshTime(time: Long): String =
    formatNotificationLogTime(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))
