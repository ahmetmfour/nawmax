package com.ahmetm4.hyperislandpro

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class IslandNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification
        val extras = n.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = (extras.getCharSequence("android.bigText") ?: extras.getCharSequence("android.text"))?.toString().orEmpty()
        if (title.isBlank() && body.isBlank()) return
        val actions = n.actions.orEmpty()
        val actionIndex = actions.indexOfFirst { a ->
            a.remoteInputs?.isNotEmpty() == true
        }
        getSharedPreferences("island", MODE_PRIVATE).edit()
            .putString("notification_title", title.take(100))
            .putString("notification_body", body.take(220))
            .putString("notification_package", sbn.packageName)
            .putLong("notification_time", System.currentTimeMillis())
            .putString("notification_key", sbn.key)
            .putInt("reply_action_index", actionIndex)
            .apply()
        sendBroadcast(Intent(IslandOverlayService.ACTION_REFRESH).setPackage(packageName))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        sendBroadcast(Intent(IslandOverlayService.ACTION_REFRESH).setPackage(packageName))
    }
}
