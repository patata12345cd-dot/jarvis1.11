package com.demi.jarvis

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Modo conducción: avisa a Jarvis cuando llega un mensaje (necesita acceso a las notificaciones). */
class NotifService : NotificationListenerService() {
    private var last = ""

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val svc = JarvisService.instance ?: return
        if (!svc.drivingMode() || sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.category != Notification.CATEGORY_MESSAGE) return
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        val sig = sbn.key + text
        if (sig == last) return
        last = sig
        val action = n.actions?.firstOrNull { a -> a.remoteInputs?.isNotEmpty() == true }
        svc.onIncomingMessage(title, text, action)
    }
}
