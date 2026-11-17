package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.model.CursorTeamRole
import com.example.model.DeviceNotificationItem
import com.example.runtime.AgentRuntimeBridge
import com.example.runtime.NotificationBridgeController

class SwarmNotificationListenerService : NotificationListenerService(), NotificationBridgeController {

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "SwarmNotificationListenerService connected")
        AgentRuntimeBridge.attachNotificationListener(this)
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "SwarmNotificationListenerService disconnected")
        AgentRuntimeBridge.detachNotificationListener()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActiveNotifications()
    }

    override fun refreshActiveNotifications() {
        val list = runCatching {
            val active = activeNotifications ?: emptyArray()
            val pm = packageManager
            active
                .filter { it.packageName != packageName }
                .sortedByDescending { it.postTime }
                .take(40)
                .map { sbn ->
                    val notif = sbn.notification
                    val extras = notif.extras
                    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                    val body = (
                        extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                            ?: extras?.getCharSequence(Notification.EXTRA_TEXT)
                        )?.toString()?.trim().orEmpty()
                    val appLabel = runCatching {
                        val info = pm.getApplicationInfo(sbn.packageName, 0)
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(sbn.packageName.substringAfterLast("."))

                    val hasReply = findReplyAction(notif) != null
                    DeviceNotificationItem(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appName = appLabel,
                        title = title.ifBlank { appLabel },
                        text = body.ifBlank { "Notification update" },
                        timestampMs = sbn.postTime,
                        canReply = hasReply,
                        isOngoing = sbn.isOngoing
                    )
                }
        }.getOrElse { error ->
            Log.w(TAG, "Could not read active notifications", error)
            emptyList()
        }
        AgentRuntimeBridge.publishNotifications(list)
    }

    override fun replyToNotification(key: String, replyText: String): Boolean {
        if (replyText.isBlank()) return false
        return runCatching {
            val sbn = activeNotifications?.firstOrNull { it.key == key } ?: return false
            val actionPair = findReplyAction(sbn.notification) ?: return false
            val (action, remoteInputs) = actionPair
            val fillIntent = Intent()
            val results = Bundle()
            for (input in remoteInputs) {
                results.putCharSequence(input.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(remoteInputs, fillIntent, results)
            action.actionIntent.send(this, 0, fillIntent)
            AgentRuntimeBridge.addLog(
                title = "Notification Reply Sent",
                detail = "Replied \"$replyText\" to ${sbn.packageName.substringAfterLast(".")}",
                role = CursorTeamRole.REPLY
            )
            refreshActiveNotifications()
            true
        }.getOrElse { error ->
            Log.e(TAG, "Failed to reply to notification", error)
            false
        }
    }

    override fun dismissNotification(key: String): Boolean {
        return runCatching {
            cancelNotification(key)
            refreshActiveNotifications()
            true
        }.getOrDefault(false)
    }

    override fun dismissAllNotifications(): Boolean {
        return runCatching {
            cancelAllNotifications()
            refreshActiveNotifications()
            true
        }.getOrDefault(false)
    }

    private fun findReplyAction(notification: Notification): Pair<Notification.Action, Array<RemoteInput>>? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val remoteInputs = action.remoteInputs
            if (!remoteInputs.isNullOrEmpty() && action.actionIntent != null) {
                return action to remoteInputs
            }
        }
        return null
    }

    companion object {
        private const val TAG = "SwarmNotifListener"
    }
}
