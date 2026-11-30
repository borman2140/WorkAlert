package sk.workalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            GroupNotifications.ACTION_GROUP_SIGNAL -> {
                val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
                AlertTone.vibrateOnly(context)
                val pendingResult = goAsync()
                WorkAlertBackend.sendGroupSignal(groupId) { result ->
                    result.onFailure { Log.e("WorkAlert", "Group signal delivery failed", it) }
                    pendingResult.finish()
                }
            }

            GroupNotifications.ACTION_GROUP_DISMISS -> {
                val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID) ?: return
                GroupNotifications.cancel(context, groupId)
            }

            WorkAlertNotification.ACTION_SIGNAL -> {
                AlertTone.vibrateOnly(context)
                val pendingResult = goAsync()
                WorkAlertBackend.sendSignal {
                    it.onFailure { error -> Log.e("WorkAlert", "Signal delivery failed", error) }
                    pendingResult.finish()
                }
            }

            WorkAlertNotification.ACTION_STOP -> {
                WorkAlertSession.stop(context)
                WorkAlertNotification.cancel(context)
            }
        }
    }
}
