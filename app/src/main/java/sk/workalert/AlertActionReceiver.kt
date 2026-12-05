package sk.workalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.os.Handler
import android.os.Looper

class AlertActionReceiver : BroadcastReceiver() {
    private data class PendingTap(val eventId: String, val runnable: Runnable, val finish: () -> Unit)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            GroupNotifications.ACTION_GROUP_SIGNAL -> handleSignalTap(context, intent)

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
    private fun handleSignalTap(context: Context, intent: Intent) {
        val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
        val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
        if (!GroupNotifications.isEnabled(context, groupId)) return

        val signalStatus = GroupNotifications.signalStatus(context, groupId)
        val eventId = GroupNotifications.currentEventId(context, groupId)
        val isActive = signalStatus in setOf("pending", "yes", "no") && !eventId.isNullOrBlank()
        if (!isActive) {
            pendingSignalTaps.remove(groupId)?.let { pending ->
                signalTapHandler.removeCallbacks(pending.runnable)
                pending.finish()
            }
            sendSignal(context, groupId)
            return
        }

        val previousTap = pendingSignalTaps.remove(groupId)
        if (previousTap != null && previousTap.eventId == eventId) {
            signalTapHandler.removeCallbacks(previousTap.runnable)
            previousTap.finish()
            AlertTone.vibrateOnly(context)
            val pendingResult = goAsync()
            GroupNotifications.clearSignal(context, groupId, groupName, eventId!!) { result ->
                result.onFailure { Log.e("WorkAlert", "Group signal reset failed", it) }
                pendingResult.finish()
            }
            return
        }
        if (previousTap != null) {
            signalTapHandler.removeCallbacks(previousTap.runnable)
            previousTap.finish()
        }

        val pendingResult = goAsync()
        lateinit var tap: PendingTap
        val runnable = Runnable {
            if (pendingSignalTaps[groupId] !== tap) {
                pendingResult.finish()
                return@Runnable
            }
            pendingSignalTaps.remove(groupId)
            if (GroupNotifications.isEnabled(context, groupId)) {
                AlertTone.vibrateOnly(context)
                sendSignal(context, groupId, pendingResult)
            } else {
                pendingResult.finish()
            }
        }
        tap = PendingTap(eventId!!, runnable) { pendingResult.finish() }
        pendingSignalTaps[groupId] = tap
        signalTapHandler.postDelayed(runnable, NOTIFICATION_DOUBLE_TAP_WINDOW_MS)
    }

    private fun sendSignal(context: Context, groupId: String, existingResult: BroadcastReceiver.PendingResult? = null) {
        val pendingResult = existingResult ?: goAsync()
        WorkAlertBackend.sendGroupSignal(groupId) { result ->
            result.onFailure { Log.e("WorkAlert", "Group signal delivery failed", it) }
            pendingResult.finish()
        }
    }

    companion object {
        // Notification taps can be separated by shade animation/re-opening; wait before treating one as a single tap.
        private const val NOTIFICATION_DOUBLE_TAP_WINDOW_MS = 2000L
        private val signalTapHandler = Handler(Looper.getMainLooper())
        private val pendingSignalTaps = mutableMapOf<String, PendingTap>()
    }

}
