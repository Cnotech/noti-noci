package com.lurenjia534.notificationnotification

import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

internal const val NOTE_NOTIFICATION_ID = 1001
internal const val NOTE_CHANNEL = "Notice_Memo"

private fun save(context: Context, title: String, message: String) {
    val sharedPreferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    val editor = sharedPreferences.edit()
    editor.putString(TITLE_KEY, title)
    editor.putString(CONTENT_KEY, message)
    editor.apply()
}

private fun clear(context: Context) {
    val sharedPreferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    val editor = sharedPreferences.edit()
    editor.clear()
    editor.apply()
}

fun read(context: Context, key: String): String {
    val sharedPreferences =
        context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    return sharedPreferences.getString(key, null) ?: ""
}

fun clearNotification(context: Context) {
    clear(context)
    val notificationManager = NotificationManagerCompat.from(context)
    notificationManager.cancel(NOTE_NOTIFICATION_ID)
    NotificationLog(context).record("已手动清除当前通知")
    cancelNotificationRefresh(context)
    backHome(context)
}

fun sendNotification(context: Context, title: String, message: String) {
    // 保存通知内容
    save(context, title, message)
    scheduleNotificationRefresh(context)

    // 检查通知权限是否开启
    val areNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    if (!areNotificationsEnabled) {
        NotificationLog(context).record("手动发布受阻，应用通知权限未开启")
        AlertDialog.Builder(context)
            .setTitle("请打开通知权限")
            .setMessage("需要获取通知权限才能正常运行，点击确定跳转到设置界面")
            .setPositiveButton("确定") { _, _ ->
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.fromParts("package", context.packageName, null)
                ContextCompat.startActivity(context, intent, null)
            }
            .setNegativeButton("取消", null)
            .show()
        return
    }

    postNoteNotification(context, title, message, "手动发布")
    backHome(context)
}

internal fun postSavedNotification(
    context: Context,
    action: String,
    cancelBeforePosting: Boolean = false,
): Boolean {
    val preferences = context.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    val title = preferences.getString(TITLE_KEY, null)
    val message = preferences.getString(CONTENT_KEY, null)
    if (title == null || message == null) {
        NotificationLog(context).record("$action 已跳过，没有保存的通知")
        return false
    }
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        NotificationLog(context).record("$action 受阻，应用通知权限未开启")
        return false
    }

    return postNoteNotification(context, title, message, action, cancelBeforePosting)
}

internal fun postNoteNotification(
    context: Context,
    title: String,
    message: String,
    action: String,
    cancelBeforePosting: Boolean = false,
    reminder: PeriodicReminder? = null,
    silent: Boolean = false,
): Boolean {
    val notificationManager = context.getSystemService(NotificationManager::class.java)
    val log = NotificationLog(context)
    if (!notificationManager.areNotificationsEnabled()) {
        log.record("$action 受阻，应用通知权限未开启")
        return false
    }

    // 创建一个通知通道
    val channelId = NOTE_CHANNEL
    val channelName = NOTE_CHANNEL
    val channel = NotificationChannel(
        channelId, channelName, NotificationManager.IMPORTANCE_HIGH
    )
    notificationManager.createNotificationChannel(channel)
    if (notificationManager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) {
        log.record("$action 受阻，通知渠道已关闭")
        return false
    }

    // 配置通知点击意图
    val notificationIntent = Intent(context, MainActivity::class.java).apply {
        if (reminder != null) {
            setAction(OPEN_REMINDER)
            data = reminder.uri()
        }
        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    val contentIntent = PendingIntent.getActivity(
        context, 0, notificationIntent,
        PendingIntent.FLAG_IMMUTABLE
    )

    // 配置通知删除意图
    val deleteIntent = if (reminder != null) reminder.broadcast(context, RESTORE_REMINDER)
    else PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, NotificationReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // 构建通知
    val notification = NotificationCompat.Builder(context, channelId)
        .setContentTitle(title)
        .setContentText(message)
        .setWhen(System.currentTimeMillis())
        .setSmallIcon(R.drawable.ic_launcher_foreground) // 设置通知图标
        .setPriority(NotificationCompat.PRIORITY_HIGH) // 设置优先级
        .setOngoing(true)
        .setContentIntent(contentIntent)
        .setDeleteIntent(deleteIntent)
        .apply {
            if (reminder != null) {
                setSubText("周期提醒")
                setSilent(silent)
                addAction(R.drawable.ic_launcher_foreground, "完成本次", reminder.broadcast(context, COMPLETE_REMINDER))
            }
        }
        .build()

    try {
        if (cancelBeforePosting) notificationManager.cancel(reminder?.id, NOTE_NOTIFICATION_ID)
        notificationManager.notify(reminder?.id, NOTE_NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
        log.record("$action 失败，系统拒绝发布通知")
        return false
    }
    log.record("$action 已提交给系统")
    return true
}
