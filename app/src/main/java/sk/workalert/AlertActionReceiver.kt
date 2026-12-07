package sk.workalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.RemoteInput
import android.os.Handler
import android.os.Looper
import android.util.Log

class AlertActionReceiver : BroadcastReceiver() {
    companion object {
        private const val SIGNAL_DOUBLE_TAP_DELAY_MS = 800L

        private data class PendingSignalTap(
            val eventId: String,
            val pendingResult: BroadcastReceiver.PendingResult,
            val runnable: Runnable
        )

        private val signalTapHandler = Handler(Looper.getMainLooper())
        private val pendingSignalTaps = mutableMapOf<String, PendingSignalTap>()
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            GroupNotifications.ACTION_GROUP_MESSAGE_CLEAR -> {
                val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
                val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
                val eventId = intent.getStringExtra(GroupNotifications.EXTRA_EVENT_ID) ?: return
                if (!GroupNotifications.isEnabled(context, groupId) ||
                    !GroupNotifications.canAnswer(context, groupId, eventId)
                ) return
                AlertTone.vibrateOnly(context)
                val pendingResult = goAsync()
                GroupNotifications.clearSignal(context, groupId, groupName, eventId) { result ->
                    result.onFailure { Log.e("WorkAlert", "Message reset failed for $groupName", it) }
                    pendingResult.finish()
                }
            }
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
                if (intent.getStringExtra(GroupNotifications.EXTRA_CARD_TYPE) != "signal") return
                if (!GroupNotifications.isEnabled(context, groupId)) return
                val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
                val signalStatus = GroupNotifications.signalStatus(context, groupId)
                val eventId = GroupNotifications.currentEventId(context, groupId)
                val isActive = signalStatus in setOf("pending", "yes", "no") && !eventId.isNullOrBlank()

                if (isActive && eventId != null) {
                    val pendingTap = pendingSignalTaps[groupId]
                    if (pendingTap != null && pendingTap.eventId == eventId) {
                        pendingSignalTaps.remove(groupId)
                        signalTapHandler.removeCallbacks(pendingTap.runnable)
                        pendingTap.pendingResult.finish()
                        AlertTone.vibrateOnly(context)
                        val clearResult = goAsync()
                        GroupNotifications.clearSignal(context, groupId, groupName, eventId) { result ->
                            result.onFailure { Log.e("WorkAlert", "Group signal reset failed for $groupName", it) }
                            clearResult.finish()
                        }
                        return
                    }
                    pendingTap?.let {
                        pendingSignalTaps.remove(groupId)
                        signalTapHandler.removeCallbacks(it.runnable)
                        it.pendingResult.finish()
                    }
                    val pendingResult = goAsync()
                    lateinit var task: Runnable
                    task = Runnable {
                        if (pendingSignalTaps[groupId]?.runnable !== task) return@Runnable
                        pendingSignalTaps.remove(groupId)
                        AlertTone.vibrateOnly(context)
                        WorkAlertBackend.sendGroupSignal(groupId) { result ->
                            result.onFailure { Log.e("WorkAlert", "Group signal delivery failed", it) }
                            pendingResult.finish()
                        }
                    }
                    pendingSignalTaps[groupId] = PendingSignalTap(eventId, pendingResult, task)
                    signalTapHandler.postDelayed(task, SIGNAL_DOUBLE_TAP_DELAY_MS)
                    return
                }

                pendingSignalTaps.remove(groupId)?.let {
                    signalTapHandler.removeCallbacks(it.runnable)
                    it.pendingResult.finish()
                }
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
