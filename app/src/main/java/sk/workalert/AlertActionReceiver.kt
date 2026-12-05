package sk.workalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.ActivityOptions
import android.app.PendingIntent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.os.Handler
import android.os.Looper

class AlertActionReceiver : BroadcastReceiver() {
    private data class PendingTap(val eventId: String, val runnable: Runnable, val finish: () -> Unit)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            GroupNotifications.ACTION_GROUP_SIGNAL -> handleSignalTap(context, intent)
            GroupNotifications.ACTION_GROUP_RESET -> handleMessageReset(context, intent)
            GroupNotifications.ACTION_GROUP_MESSAGE_REPLY -> handleMessageReply(context, intent)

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
    private fun handleMessageReset(context: Context, intent: Intent) {
        val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
        val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
        val eventId = intent.getStringExtra(GroupNotifications.EXTRA_EVENT_ID) ?: return
        if (!GroupNotifications.isEnabled(context, groupId)) return
        if (GroupNotifications.currentEventId(context, groupId) != eventId) return
        AlertTone.vibrateOnly(context)
        val pendingResult = goAsync()
        GroupNotifications.clearSignal(context, groupId, groupName, eventId) { result ->
            result.onFailure { Log.e("WorkAlert", "Message reset failed", it) }
            pendingResult.finish()
        }
    }

    private fun handleMessageReply(context: Context, intent: Intent) {
        val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
        if (!GroupNotifications.isEnabled(context, groupId)) return
        val text = android.app.RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(GroupNotifications.EXTRA_REMOTE_REPLY_TEXT)
            ?.toString()?.trim()?.take(100)
            ?.takeIf { it.isNotBlank() } ?: return
        AlertTone.vibrateOnly(context)
        val pendingResult = goAsync()
        WorkAlertBackend.sendGroupSignal(groupId, text) { result ->
            result.onFailure { Log.e("WorkAlert", "Message reply failed", it) }
            pendingResult.finish()
        }
    }

    private fun handleSignalTap(context: Context, intent: Intent) {
        val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
        val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME) ?: "WorkAlert"
        if (!GroupNotifications.isEnabled(context, groupId)) return
        val cardType = intent.getStringExtra(GroupNotifications.EXTRA_CARD_TYPE) ?: "signal"

        val signalStatus = GroupNotifications.signalStatus(context, groupId)
        val eventId = GroupNotifications.currentEventId(context, groupId)
        val isActive = signalStatus in setOf("pending", "yes", "no") && !eventId.isNullOrBlank()
        if (!isActive) {
            pendingSignalTaps.remove(groupId)?.let { pending ->
                signalTapHandler.removeCallbacks(pending.runnable)
                pending.finish()
            }
            if (cardType == "message") openMessageComposer(context, groupId, groupName)
            else sendSignal(context, groupId)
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
                if (cardType == "message") {
                    openMessageComposer(context, groupId, groupName)
                    pendingResult.finish()
                } else {
                    AlertTone.vibrateOnly(context)
                    sendSignal(context, groupId, pendingResult)
                }
            } else {
                pendingResult.finish()
            }
        }
        tap = PendingTap(eventId!!, runnable) { pendingResult.finish() }
        pendingSignalTaps[groupId] = tap
        val delayMs = if (cardType == "message") MESSAGE_DOUBLE_TAP_WINDOW_MS else NOTIFICATION_DOUBLE_TAP_WINDOW_MS
        signalTapHandler.postDelayed(runnable, delayMs)
    }

    private fun openMessageComposer(context: Context, groupId: String, groupName: String) {
        val composeIntent = Intent(context, MessageComposerActivity::class.java).apply {
            data = Uri.parse("workalert://group/${Uri.encode(groupId)}/compose")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(GroupNotifications.EXTRA_GROUP_ID, groupId)
            putExtra(GroupNotifications.EXTRA_GROUP_NAME, groupName)
        }
        try {
            val pendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val creatorOptions = ActivityOptions.makeBasic().apply {
                    setPendingIntentCreatorBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                }
                PendingIntent.getActivity(
                    context, groupId.hashCode() + 9000000, composeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    creatorOptions.toBundle()
                )
            } else {
                PendingIntent.getActivity(
                    context, groupId.hashCode() + 9000000, composeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val senderOptions = ActivityOptions.makeBasic().apply {
                    setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                }
                pendingIntent.send(context, 0, null, null, null, null, senderOptions.toBundle())
            } else {
                pendingIntent.send()
            }
        } catch (error: PendingIntent.CanceledException) {
            Log.e("WorkAlert", "Could not open message composer", error)
        }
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
        private const val NOTIFICATION_DOUBLE_TAP_WINDOW_MS = 1500L
        private const val MESSAGE_DOUBLE_TAP_WINDOW_MS = 450L
        private val signalTapHandler = Handler(Looper.getMainLooper())
        private val pendingSignalTaps = mutableMapOf<String, PendingTap>()
    }

}
