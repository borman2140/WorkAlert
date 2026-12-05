package sk.workalert

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout

/**
 * Shows only the message composer when opened from the notification.
 * It deliberately does not launch MainActivity.
 */
class MessageComposerActivity : Activity() {
    private var composerDialog: AlertDialog? = null
    private var activeGroupId: String? = null
    private var activeGroupName: String = "WorkAlert"
    private var eventIdAtOpen: String? = null
    private var firstTapAt: Long = 0L
    private val composerHandler = Handler(Looper.getMainLooper())
    private var composerShowRunnable: Runnable? = null
    private var resettingSignal = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID)
        if (groupId.isNullOrBlank() || !GroupNotifications.isEnabled(this, groupId)) {
            finish()
            return
        }
        val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME).orEmpty()
            .ifBlank { "WorkAlert" }
        activeGroupId = groupId
        activeGroupName = groupName
        eventIdAtOpen = GroupNotifications.currentEventId(this, groupId)
            ?.takeIf { GroupNotifications.signalStatus(this, groupId) in setOf("pending", "yes", "no") }
        firstTapAt = SystemClock.elapsedRealtime()
        if (eventIdAtOpen == null) {
            showComposer(groupId, groupName)
        } else {
            showWaitingState()
            composerShowRunnable = Runnable { showComposer(groupId, groupName) }
            composerHandler.postDelayed(composerShowRunnable!!, COMPOSER_DELAY_MS)
        }


    }


    private fun showWaitingState() {
        val message = TextView(this).apply {
            text = WorkAlertLanguage.text(
                this@MessageComposerActivity,
                "Ťuknite znova na žlté tlačidlo a zrušte signál",
                "Нажмите жёлтую кнопку ещё раз, чтобы сбросить сигнал",
                "Tap the yellow button again to reset the signal"
            )
            setTextColor(Color.rgb(169, 183, 194))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(24), dp(32), dp(24))
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(16, 24, 32))
            addView(message, FrameLayout.LayoutParams(-1, -1))
        })
    }

    private fun showComposer(groupId: String, groupName: String) {
        if (isFinishing || composerDialog != null) return
                val input = EditText(this).apply {
                    hint = WorkAlertLanguage.text(this@MessageComposerActivity, "Krátka správa", "Короткое сообщение", "Short message")
                    setTextColor(Color.rgb(242, 245, 247))
                    setHintTextColor(Color.rgb(169, 183, 194))
                    textSize = 18f
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
                    imeOptions = EditorInfo.IME_ACTION_SEND
                    filters = arrayOf(InputFilter.LengthFilter(100))
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    background = GradientDrawable().apply {
                        setColor(Color.rgb(36, 52, 66))
                        cornerRadius = dp(12).toFloat()
                    }
                }
        
                val inputContainer = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(10), dp(18), dp(8))
                    addView(input, LinearLayout.LayoutParams(-1, -2))
                }
        
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        
                val dialog = AlertDialog.Builder(this)
                    .setTitle(
                        WorkAlertLanguage.text(
                            this,
                            "Správa pre skupinu „$groupName“",
                            "Сообщение для группы «$groupName»",
                            "Message for group “$groupName”"
                        )
                    )
                    .setView(inputContainer)
                    .setNegativeButton(WorkAlertLanguage.text(this, "ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
                    .setPositiveButton(WorkAlertLanguage.text(this, "ODOSLAŤ", "ОТПРАВИТЬ", "SEND"), null)
                    .create()
        
                composerDialog = dialog
                dialog.setOnCancelListener { finish() }
                dialog.setOnDismissListener { if (!isFinishing) finish() }
                dialog.setOnShowListener {
                    val sendButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    sendButton.setOnClickListener {
                        val message = input.text.toString().trim()
                        if (message.isBlank()) {
                            input.error = WorkAlertLanguage.text(this, "Zadajte správu", "Введите сообщение", "Enter a message")
                            return@setOnClickListener
                        }
        
                        sendButton.isEnabled = false
                        AlertTone.vibrateOnly(applicationContext)
                        WorkAlertBackend.sendGroupSignal(groupId, message) { result ->
                            runOnUiThread {
                                result.onSuccess {
                                    dialog.dismiss()
                                }.onFailure {
                                    sendButton.isEnabled = true
                                    input.error = WorkAlertLanguage.text(
                                        this,
                                        "Správu sa nepodarilo odoslať. Skontrolujte pripojenie.",
                                        "Не удалось отправить сообщение. Проверьте подключение.",
                                        "Message could not be sent. Check your connection."
                                    )
                                }
                            }
                        }
                    }
        
                    input.requestFocus()
                    input.postDelayed({
                        input.requestFocus()
                        (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                            ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
                    }, 180)
                }
                dialog.show()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val groupId = activeGroupId ?: return
        val incomingGroupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID)
        val now = SystemClock.elapsedRealtime()
        val isQuickRepeat = incomingGroupId == groupId && now - firstTapAt <= DOUBLE_TAP_WINDOW_MS
        firstTapAt = now
        if (!isQuickRepeat || resettingSignal) return

        val eventId = eventIdAtOpen ?: return
        if (GroupNotifications.currentEventId(this, groupId) != eventId ||
            GroupNotifications.signalStatus(this, groupId) !in setOf("pending", "yes", "no")
        ) return

        resettingSignal = true
        AlertTone.vibrateOnly(applicationContext)
        GroupNotifications.clearSignal(this, groupId, activeGroupName, eventId) { result ->
            runOnUiThread {
                resettingSignal = false
                result.onSuccess {
                    composerDialog?.dismiss()
                    finish()
                }.onFailure { error ->
                    Log.e("WorkAlert", "Could not reset notification signal", error)
                    Toast.makeText(
                        this,
                        WorkAlertLanguage.text(this, "Signál sa nepodarilo vynulovať", "Не удалось сбросить сигнал", "Could not reset the signal"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    companion object {
        private const val DOUBLE_TAP_WINDOW_MS = 2500L
        private const val COMPOSER_DELAY_MS = 1500L
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
