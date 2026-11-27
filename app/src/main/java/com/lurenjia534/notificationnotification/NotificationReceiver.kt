package com.lurenjia534.notificationnotification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationLog(context).record("收到系统的通知移除回调")
        if (postSavedNotification(context, "恢复通知")) {
            scheduleNotificationRefresh(context)
        }

    }
}
