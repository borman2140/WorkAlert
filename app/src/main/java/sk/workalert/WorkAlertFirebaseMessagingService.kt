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
                val groupId = data["groupId"]
                val eventId = data["eventId"]
                if (groupId.isNullOrBlank() || eventId.isNullOrBlank()) {
                    // Keep the stable 2.0 paired-device signal path working.
                    AlertTone.play(applicationContext)
                    return
                }
                val groupName = data["groupName"] ?: "WorkAlert"
                val status = data["status"] ?: "pending"
                val revision = data["revision"]?.toLongOrNull() ?: 0L
                GroupNotifications.updateSignal(applicationContext, groupId, groupName, eventId, status, revision)
                val senderUid = data["senderUid"]
                val currentUid = FirebaseAuth.getInstance().currentUser?.uid
                if (senderUid != currentUid) {
                    Log.i("WorkAlertFCM", "Incoming group signal received")
                    AlertTone.play(applicationContext)
                }
            }
            "WORKALERT_SIGNAL_STATUS" -> {
                val groupId = data["groupId"] ?: return
                val eventId = data["eventId"] ?: return
                val groupName = data["groupName"] ?: "WorkAlert"
                val status = data["status"] ?: return
                val revision = data["revision"]?.toLongOrNull() ?: 0L
                GroupNotifications.updateSignal(applicationContext, groupId, groupName, eventId, status, revision)
            }
        }
    }
}
