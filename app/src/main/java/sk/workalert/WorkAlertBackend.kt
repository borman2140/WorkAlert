package sk.workalert

import com.google.firebase.functions.FirebaseFunctions

data class WorkGroup(
    val groupId: String,
    val name: String,
    val isAdmin: Boolean,
    val signalSound: String = "custom_3841"
)

object WorkAlertBackend {
    private val functions: FirebaseFunctions by lazy {
        FirebaseFunctions.getInstance("europe-west1")
    }

    private fun call(name: String, data: Map<String, Any?> = emptyMap(), done: (Result<Map<*, *>>) -> Unit) {
        FirebaseBootstrap.ensureSignedIn { authResult ->
            authResult.onSuccess {
                functions.getHttpsCallable(name).call(data)
                    .addOnSuccessListener { result ->
                        @Suppress("UNCHECKED_CAST")
                        done(Result.success(result.getData() as? Map<*, *> ?: emptyMap<Any, Any>()))
                    }
                    .addOnFailureListener { done(Result.failure(it)) }
            }.onFailure { done(Result.failure(it)) }
        }
    }

    fun registerDevice(token: String, onComplete: (Result<Unit>) -> Unit = {}) {
        FirebaseBootstrap.ensureSignedIn { authResult ->
            authResult.onSuccess {
                functions.getHttpsCallable("registerDevice").call(mapOf("fcmToken" to token))
                    .addOnSuccessListener { onComplete(Result.success(Unit)) }
                    .addOnFailureListener { onComplete(Result.failure(it)) }
            }.onFailure { onComplete(Result.failure(it)) }
        }
    }

    fun createGroup(name: String, done: (Result<Pair<WorkGroup, String>>) -> Unit) {
        call("createGroup", mapOf("name" to name)) { result ->
            result.onSuccess { data ->
                val id = data["groupId"] as? String
                val groupName = data["name"] as? String ?: name
                val code = data["code"] as? String
                if (id.isNullOrBlank() || code.isNullOrBlank()) done(Result.failure(IllegalStateException("Invalid createGroup response")))
                else done(Result.success(WorkGroup(id, groupName, true, data["signalSound"] as? String ?: "custom_3841") to code))
            }.onFailure { done(Result.failure(it)) }
        }
    }

    fun joinGroup(code: String, done: (Result<WorkGroup>) -> Unit) {
        call("joinGroupWithCode", mapOf("code" to code)) { result ->
            result.onSuccess { data ->
                val id = data["groupId"] as? String
                val name = data["name"] as? String
                if (id.isNullOrBlank() || name.isNullOrBlank()) done(Result.failure(IllegalStateException("Invalid join response")))
                else done(Result.success(WorkGroup(id, name, false, data["signalSound"] as? String ?: "custom_3841")))
            }.onFailure { done(Result.failure(it)) }
        }
    }

    fun listGroups(done: (Result<List<WorkGroup>>) -> Unit) {
        call("listMyGroups") { result ->
            result.onSuccess { data ->
                val items = data["groups"] as? List<*> ?: emptyList<Any>()
                val groups = items.mapNotNull { item ->
                    val map = item as? Map<*, *> ?: return@mapNotNull null
                    val id = map["groupId"] as? String ?: return@mapNotNull null
                    val name = map["name"] as? String ?: "WorkAlert"
                    WorkGroup(id, name, map["isAdmin"] as? Boolean ?: false, map["signalSound"] as? String ?: "custom_3841")
                }
                done(Result.success(groups))
            }.onFailure { done(Result.failure(it)) }
        }
    }

    fun setGroupSignalSound(groupId: String, soundId: String, done: (Result<Unit>) -> Unit = {}) =
        unitCall("setGroupSignalSound", mapOf("groupId" to groupId, "soundId" to soundId), done)

    fun renameGroup(groupId: String, name: String, done: (Result<Unit>) -> Unit) =
        unitCall("renameGroup", mapOf("groupId" to groupId, "name" to name), done)

    fun regenerateGroupCode(groupId: String, done: (Result<String>) -> Unit) {
        call("regenerateGroupCode", mapOf("groupId" to groupId)) { result ->
            result.onSuccess { data ->
                val code = data["code"] as? String
                if (code.isNullOrBlank()) done(Result.failure(IllegalStateException("No group code returned")))
                else done(Result.success(code))
            }.onFailure { done(Result.failure(it)) }
        }
    }

    fun getGroupCode(groupId: String, done: (Result<String>) -> Unit) {
        call("getGroupCode", mapOf("groupId" to groupId)) { result ->
            result.onSuccess { data ->
                val code = data["code"] as? String
                if (code.isNullOrBlank()) done(Result.failure(IllegalStateException("No group code returned")))
                else done(Result.success(code))
            }.onFailure { done(Result.failure(it)) }
        }
    }

    fun leaveGroup(groupId: String, done: (Result<Unit>) -> Unit) =
        unitCall("leaveGroup", mapOf("groupId" to groupId), done)

    fun deleteGroup(groupId: String, done: (Result<Unit>) -> Unit) =
        unitCall("deleteGroup", mapOf("groupId" to groupId), done)

    fun sendGroupSignal(groupId: String, done: (Result<Unit>) -> Unit = {}) =
        unitCall("sendGroupSignal", mapOf("groupId" to groupId), done)

    fun answerGroupSignal(groupId: String, eventId: String, answer: String, done: (Result<Unit>) -> Unit = {}) =
        unitCall("answerGroupSignal", mapOf("groupId" to groupId, "eventId" to eventId, "answer" to answer), done)

    private fun unitCall(name: String, data: Map<String, Any?>, done: (Result<Unit>) -> Unit) {
        call(name, data) { result ->
            result.onSuccess { done(Result.success(Unit)) }
                .onFailure { done(Result.failure(it)) }
        }
    }
}
