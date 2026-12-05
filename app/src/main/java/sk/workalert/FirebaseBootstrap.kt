package sk.workalert

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging

/** Creates a stable anonymous identity and registers this installation's FCM token. */
object FirebaseBootstrap {
    private const val TAG = "WorkAlertFirebase"
    private const val PREFS = "workalert_firebase"
    private const val KEY_UID = "firebase_uid"
    private const val KEY_FCM_TOKEN = "fcm_token"

    private val authLock = Any()
    private val pendingAuthentication = mutableListOf<(Result<Unit>) -> Unit>()
    private var signInInProgress = false

    /**
     * Runs [done] only after Firebase Auth has a user. All concurrent backend requests
     * share one anonymous sign-in instead of racing it and reaching callable functions
     * without an ID token.
     */
    fun ensureSignedIn(done: (Result<Unit>) -> Unit) {
        val auth = FirebaseAuth.getInstance()
        var currentUid: String? = null
        var shouldStartSignIn = false

        synchronized(authLock) {
            currentUid = auth.currentUser?.uid
            if (currentUid == null) {
                pendingAuthentication += done
                if (!signInInProgress) {
                    signInInProgress = true
                    shouldStartSignIn = true
                }
            }
        }

        if (currentUid != null) {
            done(Result.success(Unit))
            return
        }
        if (!shouldStartSignIn) return

        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                if (result.user == null) {
                    finishSignIn(Result.failure(IllegalStateException("Anonymous sign-in returned no user")))
                } else {
                    finishSignIn(Result.success(Unit))
                }
            }
            .addOnFailureListener { finishSignIn(Result.failure(it)) }
    }

    private fun finishSignIn(result: Result<Unit>) {
        val callbacks = synchronized(authLock) {
            signInInProgress = false
            pendingAuthentication.toList().also { pendingAuthentication.clear() }
        }
        callbacks.forEach { callback ->
            try {
                callback(result)
            } catch (error: Exception) {
                Log.e(TAG, "Authentication callback failed", error)
            }
        }
    }

    fun start(context: Context) {
        val appContext = context.applicationContext
        ensureSignedIn { result ->
            result.onSuccess {
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                if (uid == null) {
                    Log.e(TAG, "Firebase Auth completed without a current user")
                    return@onSuccess
                }
                appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_UID, uid).apply()
                fetchTokenAndRegister(appContext)
                Log.i(TAG, "Firebase authentication is ready")
            }.onFailure {
                Log.e(TAG, "Anonymous Firebase sign-in failed", it)
            }
        }
    }

    private fun fetchTokenAndRegister(context: Context) {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_FCM_TOKEN, token).apply()
                WorkAlertBackend.registerDevice(token) { result ->
                    result.onSuccess { Log.i(TAG, "Device registered with WorkAlert backend") }
                        .onFailure { Log.e(TAG, "Device registration failed", it) }
                }
            }
            .addOnFailureListener { Log.e(TAG, "Unable to obtain FCM token", it) }
    }

    internal fun storeNewToken(context: Context, token: String) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_FCM_TOKEN, token).apply()

        ensureSignedIn { result ->
            result.onSuccess {
                WorkAlertBackend.registerDevice(token) { registration ->
                    registration.onFailure { Log.e(TAG, "Refreshed token registration failed", it) }
                }
            }.onFailure {
                Log.e(TAG, "Could not authenticate before registering refreshed token", it)
            }
        }
    }
}
