package com.lurenjia534.notificationnotification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import java.time.LocalTime
import java.time.ZonedDateTime

private const val ACTION_REFRESH_NOTIFICATION = "com.cnotech.notinoci.action.REFRESH_NOTIFICATION"
private const val LAST_REFRESH_DATE_KEY = "lastRefreshDate"
private const val REFRESH_GRACE_MINUTES = 5L
private val refreshTime = LocalTime.of(8, 0)

internal class DailyNotificationRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val log = NotificationLog(context)
        val event = when (intent.action) {
            ACTION_REFRESH_NOTIFICATION -> "收到定时刷新闹钟"
            Intent.ACTION_BOOT_COMPLETED -> "设备已重启"
            Intent.ACTION_MY_PACKAGE_REPLACED -> "应用已更新"
            Intent.ACTION_TIME_CHANGED -> "系统时间已更改"
            Intent.ACTION_TIMEZONE_CHANGED -> "系统时区已更改"
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> "收到精确闹钟授权通知"
            else -> null
        }
        if (event != null) log.record(event)

        scheduleNotificationRefresh(context)
        if (intent.action != ACTION_REFRESH_NOTIFICATION) return

        val now = ZonedDateTime.now()
        if (!isWithinNotificationRefreshWindow(now)) {
            log.record("跳过定时刷新，当前时间不在 08:00 至 08:05 的刷新时段内")
            return
        }

        val preferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
        val today = now.toLocalDate().toString()
        if (preferences.getString(LAST_REFRESH_DATE_KEY, null) == today) {
            log.record("跳过定时刷新，今天已刷新过")
            return
        }

        if (postSavedNotification(context, "定时刷新")) {
            preferences.edit { putString(LAST_REFRESH_DATE_KEY, today) }
        }
    }
}

internal fun nextNotificationRefreshAt(now: ZonedDateTime): ZonedDateTime {
    val date = now.toLocalDate()
    val today = date.atTime(refreshTime).atZone(now.zone)
    return if (today.isAfter(now)) today else date.plusDays(1).atTime(refreshTime).atZone(now.zone)
}

internal fun isWithinNotificationRefreshWindow(now: ZonedDateTime): Boolean {
    val scheduled = now.toLocalDate().atTime(refreshTime).atZone(now.zone)
    return !now.isBefore(scheduled) && now.isBefore(scheduled.plusMinutes(REFRESH_GRACE_MINUTES))
}

internal fun canScheduleNotificationRefresh(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal fun scheduleNotificationRefresh(context: Context) {
    val preferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    if (!preferences.contains(TITLE_KEY)) {
        cancelNotificationRefresh(context)
        return
    }

    val log = NotificationLog(context)
    if (!canScheduleNotificationRefresh(context)) {
        cancelNotificationRefresh(context)
        log.record("未安排定时刷新，缺少精确闹钟权限")
        return
    }

    val alarm = context.getSystemService(AlarmManager::class.java)
    val operation = refreshPendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
    val nextRefresh = nextNotificationRefreshAt(ZonedDateTime.now())
    try {
        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextRefresh.toInstant().toEpochMilli(), operation)
    } catch (_: SecurityException) {
        cancelNotificationRefresh(context)
        log.record("定时刷新安排失败，系统拒绝设置精确闹钟")
        return
    }
    log.record("下次定时刷新已安排在 ${formatNotificationLogTime(nextRefresh)}")
}

internal fun cancelNotificationRefresh(context: Context) {
    val operation = refreshPendingIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
    context.getSystemService(AlarmManager::class.java).cancel(operation)
    operation.cancel()
    NotificationLog(context).record("已取消定时刷新闹钟")
}

private fun refreshPendingIntent(context: Context, flags: Int): PendingIntent? =
    PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, DailyNotificationRefreshReceiver::class.java).setAction(ACTION_REFRESH_NOTIFICATION),
        PendingIntent.FLAG_IMMUTABLE or flags,
    )
