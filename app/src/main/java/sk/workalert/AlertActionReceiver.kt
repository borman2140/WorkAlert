package sk.workalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.RemoteInput
import android.util.Log

class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            GroupNotifications.ACTION_GROUP_MESSAGE_REPLY -> {
                val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
                val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
                if (!GroupNotifications.isEnabled(context, groupId)) return
                val message = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(GroupNotifications.EXTRA_REMOTE_INPUT_MESSAGE)
                    ?.toString()?.trim().orEmpty()
                if (message.isBlank()) return
                AlertTone.vibrateOnly(context)
                val pendingResult = goAsync()
                WorkAlertBackend.sendGroupSignal(groupId, message) { result ->
                    result.onFailure { Log.e("WorkAlert", "Message delivery failed for $groupName", it) }
                    pendingResult.finish()
                }
            }
            GroupNotifications.ACTION_GROUP_SIGNAL -> {
                val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
                if (!GroupNotifications.isEnabled(context, groupId)) return
                AlertTone.vibrateOnly(context)
                val pendingResult = goAsync()
                WorkAlertBackend.sendGroupSignal(groupId) { result ->
                    result.onFailure { Log.e("WorkAlert", "Group signal delivery failed", it) }
                    pendingResult.finish()
                }
            }

            GroupNotifications.ACTION_GROUP_ANSWER -> {
                val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
                val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
                val eventId = intent.getStringExtra(GroupNotifications.EXTRA_EVENT_ID) ?: return
                val answer = intent.getStringExtra(GroupNotifications.EXTRA_ANSWER) ?: return
                if (!GroupNotifications.isEnabled(context, groupId)) return
                if (answer !in setOf("yes", "no") ||
                    !GroupNotifications.canAnswer(context, groupId, eventId)
                ) return
                val pendingResult = goAsync()
                GroupNotifications.answerSignal(context, groupId, groupName, eventId, answer) { result ->
                    result.onFailure { Log.e("WorkAlert", "Group signal response failed", it) }
                    pendingResult.finish()
                }
            }
        }
    }
}
