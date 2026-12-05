package sk.workalert

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class WorkAlertFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FirebaseBootstrap.storeNewToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        when (data["type"]) {
            "WORKALERT_SIGNAL" -> {
                val groupId = data["groupId"] ?: return
                val eventId = data["eventId"] ?: return
                val groupName = data["groupName"] ?: "WorkAlert"
                val status = data["status"] ?: "pending"
                val revision = data["revision"]?.toLongOrNull() ?: 0L
                val soundId = data["soundId"]
                GroupNotifications.updateSignal(applicationContext, groupId, groupName, eventId, status, revision, soundId, data["message"])
                if (GroupNotifications.isEnabled(applicationContext, groupId) &&
                    data["senderUid"] != FirebaseAuth.getInstance().currentUser?.uid
                ) {
                    Log.i("WorkAlertFCM", "Incoming group signal received")
                    AlertTone.playWithVibration(
                        applicationContext,
                        soundId ?: GroupNotifications.signalSound(applicationContext, groupId)
                    )
                }
            }
            "WORKALERT_SIGNAL_STATUS" -> {
                val groupId = data["groupId"] ?: return
                val eventId = data["eventId"] ?: return
                val groupName = data["groupName"] ?: "WorkAlert"
                val status = data["status"] ?: return
                val revision = data["revision"]?.toLongOrNull() ?: 0L
                GroupNotifications.updateSignal(applicationContext, groupId, groupName, eventId, status, revision, null, data["message"])
                if (status in setOf("yes", "no") &&
                    GroupNotifications.isEnabled(applicationContext, groupId) &&
                    data["responderUid"] != FirebaseAuth.getInstance().currentUser?.uid
                ) {
                    AlertTone.vibrateOnly(applicationContext)
                }
            }
            "WORKALERT_SOUND_STATUS" -> {
                val groupId = data["groupId"] ?: return
                val soundId = data["soundId"] ?: return
                GroupNotifications.setSignalSound(applicationContext, groupId, soundId)
            }
        }
    }
}

