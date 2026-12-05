package sk.workalert

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Small dialog-only window opened by the message button in a group notification. */
class MessageComposeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        window?.setDimAmount(0.60f)
        window?.setBackgroundDrawableResource(android.R.color.transparent)
        window?.decorView?.setBackgroundColor(android.graphics.Color.rgb(16, 24, 32))
        window?.statusBarColor = android.graphics.Color.rgb(16, 24, 32)
        window?.navigationBarColor = android.graphics.Color.rgb(16, 24, 32)

        val groupId = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_ID)
        if (groupId.isNullOrBlank()) {
            finish()
            return
        }
        val groupName = intent.getStringExtra(GroupNotifications.EXTRA_GROUP_NAME)
            .orEmpty().ifBlank { "WorkAlert" }

        val input = EditText(this).apply {
            hint = WorkAlertLanguage.text(this@MessageComposeActivity, "Krátka správa", "Короткое сообщение", "Short message")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            filters = arrayOf(InputFilter.LengthFilter(100))
            setSingleLine(true)
            setTextColor(android.graphics.Color.rgb(242, 245, 247))
            setHintTextColor(android.graphics.Color.rgb(169, 183, 194))
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.rgb(36, 52, 66))
                cornerRadius = dp(10).toFloat()
            }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(8))
            addView(input, LinearLayout.LayoutParams(-1, -2))
        }
        val dialog = AlertDialog.Builder(this, R.style.WorkAlertDialogTheme)
            .setTitle(WorkAlertLanguage.text(
                this,
                "Správa pre skupinu „$groupName“",
                "Сообщение для группы «$groupName»",
                "Message for group “$groupName”"
            ))
            .setView(content)
            .setNegativeButton(WorkAlertLanguage.text(this, "ZRUŠIŤ", "ОТМЕНА", "CANCEL")) { _, _ -> finish() }
            .setPositiveButton(WorkAlertLanguage.text(this, "ODOSLAŤ", "ОТПРАВИТЬ", "SEND"), null)
            .create()

        dialog.setOnDismissListener { finish() }
        dialog.setOnShowListener {
            val sendButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            sendButton.setOnClickListener {
                val message = input.text.toString().trim()
                if (message.isBlank()) {
                    input.error = WorkAlertLanguage.text(this, "Zadajte správu", "Введите сообщение", "Enter a message")
                    return@setOnClickListener
                }
                sendButton.isEnabled = false
                AlertTone.vibrateOnly(this)
                WorkAlertBackend.sendGroupSignal(groupId, message) { result ->
                    runOnUiThread {
                        result.onSuccess {
                            dialog.dismiss()
                        }.onFailure { error ->
                            sendButton.isEnabled = true
                            input.error = WorkAlertLanguage.text(
                                this,
                                "Správu sa nepodarilo odoslať. Skontrolujte pripojenie.",
                                "Не удалось отправить сообщение. Проверьте подключение.",
                                "Message could not be sent. Check the connection."
                            )
                            android.util.Log.e("WorkAlert", "Notification message send failed for $groupName", error)
                        }
                    }
                }
            }
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        dialog.show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
