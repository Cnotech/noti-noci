package com.lurenjia534.notificationnotification

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import java.time.LocalDateTime
import java.time.ZoneId

internal const val OPEN_REMINDER = "com.cnotech.notinoci.OPEN_REMINDER"
internal const val COMPLETE_REMINDER = "com.cnotech.notinoci.COMPLETE_REMINDER"
internal const val RESTORE_REMINDER = "com.cnotech.notinoci.RESTORE_REMINDER"
private const val CHECK_REMINDERS = "com.cnotech.notinoci.CHECK_REMINDERS"

// PendingIntent identity includes data, but not extras. Reject callbacks from older occurrences.
internal fun PeriodicReminder.uri(): Uri = "notinoci://reminder/$id/$occurrence".toUri()

internal fun PeriodicReminder.broadcast(context: Context, action: String): PendingIntent =
    PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java).setAction(action).setData(uri()),
        PendingIntent.FLAG_IMMUTABLE,
    )

internal class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduler = ReminderScheduler(context)
        when (intent.action) {
            COMPLETE_REMINDER, RESTORE_REMINDER -> {
                val reminder = scheduler.store.read().find { it.active && it.uri() == intent.data } ?: return
                if (intent.action == COMPLETE_REMINDER) scheduler.complete(reminder)
                else scheduler.restore(reminder)
            }
            else -> scheduler.reconcile()
        }
    }
}

internal class ReminderScheduler(private val context: Context) {
    val store = ReminderStore(context)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val log = NotificationLog(context)

    fun save(reminder: PeriodicReminder) {
        val all = store.read()
        val old = all.find { it.id == reminder.id }
        if (old?.active == true && !reminder.active) cancel(old)
        store.write(all.filterNot { it.id == reminder.id } + reminder)
        log.record("已保存周期提醒「${reminder.title}」，${reminder.frequency}，${reminder.at}")
        if (reminder.active) post(reminder, "更新")
        reconcile()
    }

    fun delete(reminder: PeriodicReminder) {
        store.write(store.read().filterNot { it.id == reminder.id })
        cancel(reminder)
        log.record("已删除周期提醒「${reminder.title}」")
        reconcile()
    }

    fun toggle(reminder: PeriodicReminder) = change(reminder) {
        it.toggle(LocalDateTime.now())
    }

    fun complete(reminder: PeriodicReminder) = change(reminder) {
        it.complete(LocalDateTime.now())
    }

    private fun change(reminder: PeriodicReminder, update: (PeriodicReminder) -> PeriodicReminder) {
        val all = store.read()
        val current = all.find { it.id == reminder.id && it.occurrence == reminder.occurrence } ?: return
        val changed = update(current)
        if (changed == current) return
        store.write(all.map { if (it.id == current.id) changed else it })
        cancel(current)
        val result = when {
            !changed.enabled -> "已暂停"
            !current.enabled -> "已恢复，下次 ${changed.at}"
            else -> "本次已完成，下次 ${changed.at}"
        }
        log.record("周期提醒「${changed.title}」$result")
        reconcile()
    }

    private fun cancel(r: PeriodicReminder) = manager.cancel(r.id, NOTE_NOTIFICATION_ID)

    private fun post(r: PeriodicReminder, action: String, refresh: Boolean = false, silent: Boolean = true) {
        postNoteNotification(
            context, r.title, r.content, "周期提醒「${r.title}」$action",
            cancelBeforePosting = refresh, reminder = r, silent = silent,
        )
    }

    fun restore(r: PeriodicReminder) {
        post(r, "清除后恢复")
        schedule(store.read())
    }

    // One alarm for the earliest occurrence or hourly refresh. Read current state even for
    // an already queued alarm, so a completed or deleted reminder cannot be resurrected.
    fun reconcile() {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val all = store.read()
        if (all.isEmpty()) {
            schedule(all)
            return
        }
        val visible = if (all.any { it.active }) manager.activeNotifications.mapNotNull { it.tag }.toSet()
        else emptySet()
        val nextHour = nextNotificationRefreshAt(now)
        val updated = all.map { r ->
            when (val action = r.actionAt(now, zone, r.id in visible)) {
                ReminderAction.REFRESH, ReminderAction.DUE -> {
                    if (action == ReminderAction.DUE) post(r, "到期", silent = false)
                    else post(r, "每小时刷新", refresh = true)
                    r.copy(refreshAt = nextHour)
                }
                ReminderAction.RESTORE, ReminderAction.NONE -> {
                    if (action == ReminderAction.RESTORE) post(r, "恢复")
                    // A backwards clock adjustment must not delay refresh by hours.
                    if (r.refreshAt != null && r.refreshAt > nextHour) r.copy(refreshAt = nextHour) else r
                }
            }
        }
        if (updated != all) store.write(updated)
        schedule(updated)
    }

    private fun schedule(reminders: List<PeriodicReminder>) {
        val zone = ZoneId.systemDefault()
        val deadline = reminders.filter { it.enabled }.minOfOrNull { it.deadline(zone) }
        val alarm = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, ReminderReceiver::class.java).setAction(CHECK_REMINDERS)
        val operation = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        if (deadline == null) {
            alarm.cancel(operation)
            return
        }
        if (canScheduleExactNotificationRefresh(context)) {
            try {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, operation)
                return
            } catch (_: SecurityException) {
                // Exact alarm access can change between the permission check and scheduling.
            }
        }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, operation)
    }
}
