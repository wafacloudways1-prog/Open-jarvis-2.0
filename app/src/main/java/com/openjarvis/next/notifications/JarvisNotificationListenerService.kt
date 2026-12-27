package com.openjarvis.next.notifications

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val canReply: Boolean
)

/**
 * Permitted Notification Listener Service.
 * Keeps only currently active non-ongoing notifications in memory while running,
 * and supports RemoteInput replies strictly after user confirmation.
 */
class JarvisNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    companion object {
        @Volatile
        private var instance: JarvisNotificationListenerService? = null

        fun activeNotificationsList(): List<CapturedNotification> {
            val svc = instance ?: return emptyList()
            val pm = svc.packageManager
            val raw: Array<StatusBarNotification> = runCatching { svc.activeNotifications }.getOrNull() ?: return emptyList()
            return raw
                .filter { !it.isOngoing && it.packageName != svc.packageName }
                .mapNotNull { sbn ->
                    val extras = sbn.notification.extras ?: return@mapNotNull null
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                    if (title.isBlank() && text.isBlank()) return@mapNotNull null
                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
                    }.getOrDefault(sbn.packageName)
                    val canReply = findReplyAction(sbn.notification) != null
                    CapturedNotification(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appLabel = appLabel,
                        title = title,
                        text = text,
                        timestamp = sbn.postTime,
                        canReply = canReply
                    )
                }
                .sortedByDescending { it.timestamp }
        }

        fun sendReply(context: Context, key: String, replyText: String): Boolean {
            val svc = instance ?: return false
            val sbn = runCatching { svc.activeNotifications }.getOrNull()
                ?.firstOrNull { it.key == key } ?: return false
            val action = findReplyAction(sbn.notification) ?: return false
            val remoteInputs = action.remoteInputs ?: return false
            val intent = Intent()
            val bundle = Bundle()
            for (ri in remoteInputs) {
                bundle.putCharSequence(ri.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
            return runCatching {
                action.actionIntent.send(context, 0, intent)
                true
            }.getOrDefault(false)
        }

        private fun findReplyAction(notification: Notification): Notification.Action? {
            return notification.actions?.firstOrNull { action ->
                action.remoteInputs != null && action.remoteInputs.isNotEmpty()
            }
        }
    }
}
