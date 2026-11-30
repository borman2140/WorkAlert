package sk.workalert

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.util.Log

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var groupsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GroupNotifications.createChannel(this)
        WorkAlertNotification.createChannel(this)
        WorkAlertSession.start(this)
        FirebaseBootstrap.start(this)
        requestNotificationPermissionIfNeeded()
        buildScreen()
        refreshGroups()
    }

    override fun onResume() {
        super.onResume()
        if (::groupsContainer.isInitialized) refreshGroups()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            refreshGroups()
        }
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(24))
            setBackgroundColor(Color.rgb(18, 22, 29))
        }

        root.addView(label("WorkAlert 2.1", 27f, Color.WHITE, Gravity.CENTER))
        status = label("Подключение к серверу…", 14f, Color.LTGRAY, Gravity.CENTER)
        status.setPadding(0, dp(8), 0, dp(14))
        root.addView(status)

        root.addView(makeButton("＋ СОЗДАТЬ ГРУППУ", Color.rgb(0, 125, 190)) { showCreateGroupDialog() })
        root.addView(makeButton("ВСТУПИТЬ ПО КОДУ", Color.rgb(0, 145, 75)) { showJoinDialog() }.apply {
            val p = layoutParams as LinearLayout.LayoutParams
            p.topMargin = dp(10)
            layoutParams = p
        })

        root.addView(label("МОИ ГРУППЫ", 16f, Color.WHITE, Gravity.START).apply {
            setPadding(0, dp(22), 0, dp(8))
        })
        groupsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(groupsContainer, LinearLayout.LayoutParams(-1, -2))

        root.addView(label("СОВМЕСТИМОСТЬ С WORKALERT 1.0", 13f, Color.LTGRAY, Gravity.START).apply {
            setPadding(0, dp(24), 0, dp(8))
        })
        root.addView(makeButton("СТАРОЕ СОПРЯЖЕНИЕ — СОЗДАТЬ КОД", Color.rgb(75, 80, 90)) {
            WorkAlertBackend.createPairCode { result ->
                runOnUiThread {
                    result.onSuccess { (code, seconds) ->
                        AlertDialog.Builder(this).setTitle("Код версии 1.0")
                            .setMessage("Код: $code\nДействует ${seconds / 60} мин.")
                            .setPositiveButton("OK", null).show()
                    }.onFailure { showError(it) }
                }
            }
        })
        root.addView(makeButton("ОТКЛЮЧИТЬ СТАРОЕ СОПРЯЖЕНИЕ", Color.rgb(90, 60, 60)) {
            confirm("Отключить старое сопряжение?", "Это затронет только связь версии 1.0.") {
                WorkAlertBackend.unlinkDevice { result ->
                    runOnUiThread { result.onSuccess { status.text = "Старое сопряжение отключено." }.onFailure { showError(it) } }
                }
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8) })

        root.addView(makeButton("ТЕСТ ЗВУКА", Color.rgb(75, 80, 90)) { AlertTone.play(this) }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        })
        root.addView(makeButton("ВЫКЛЮЧИТЬ WORKALERT", Color.rgb(55, 60, 70)) {
            WorkAlertSession.stop(this)
            WorkAlertNotification.cancel(this)
            finish()
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(10) })

        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
    }

    private fun refreshGroups() {
        WorkAlertBackend.listGroups { result ->
            runOnUiThread {
                result.onSuccess { groups ->
                    status.text = if (groups.isEmpty()) "Создай группу или вступи по коду." else "Групп: ${groups.size}"
                    GroupNotifications.sync(this, groups)
                    renderGroups(groups)
                }.onFailure {
                    status.text = "Не удалось загрузить группы."
                    showError(it)
                }
            }
        }
    }

    private fun renderGroups(groups: List<WorkGroup>) {
        groupsContainer.removeAllViews()
        if (groups.isEmpty()) {
            groupsContainer.addView(label("Пока нет групп.", 14f, Color.LTGRAY, Gravity.CENTER))
            return
        }
        groups.forEach { group ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(35, 42, 52))
                    cornerRadius = dp(14).toFloat()
                }
            }
            card.addView(label(group.name, 18f, Color.WHITE, Gravity.START))
            card.addView(label(if (group.isAdmin) "Администратор" else "Участник", 12f, Color.LTGRAY, Gravity.START).apply {
                setPadding(0, dp(3), 0, dp(10))
            })
            card.addView(makeButton("SIGNÁL — ${group.name.uppercase()}", Color.rgb(185, 40, 45)) {
                AlertTone.vibrateOnly(this)
                status.text = "Отправляю сигнал: ${group.name}…"
                WorkAlertBackend.sendGroupSignal(group.groupId) { result ->
                    runOnUiThread {
                        result.onSuccess { status.text = "Сигнал отправлен группе «${group.name}»." }
                            .onFailure { showError(it) }
                    }
                }
            })
            if (group.isAdmin) {
                card.addView(makeButton("УПРАВЛЕНИЕ ГРУППОЙ", Color.rgb(65, 85, 110)) {
                    showAdminOptions(group)
                }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8) })
            } else {
                card.addView(makeButton("ПОКИНУТЬ ГРУППУ", Color.rgb(90, 60, 60)) {
                    confirm("Покинуть группу «${group.name}»?", "Уведомление этой группы будет удалено.") {
                        WorkAlertBackend.leaveGroup(group.groupId) { result ->
                            runOnUiThread {
                                result.onSuccess { GroupNotifications.cancel(this, group.groupId); refreshGroups() }
                                    .onFailure { showError(it) }
                            }
                        }
                    }
                }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8) })
            }
            groupsContainer.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
    }

    private fun showCreateGroupDialog() {
        val input = editText("Название группы", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        AlertDialog.Builder(this).setTitle("Новая группа").setView(input)
            .setNegativeButton("ОТМЕНА", null)
            .setPositiveButton("СОЗДАТЬ", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val name = input.text.toString().trim()
                        if (name.isBlank() || name.length > 40) {
                            input.error = "Введите название до 40 символов"
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        status.text = "Создаю группу…"
                        WorkAlertBackend.createGroup(name) { result ->
                            runOnUiThread {
                                result.onSuccess { (group, code) ->
                                    AlertDialog.Builder(this).setTitle("Группа создана")
                                        .setMessage("Группа: ${group.name}\nКод приглашения: $code\n\nСохрани код. Его можно использовать повторно, пока администратор его не изменит.")
                                        .setPositiveButton("OK") { _, _ -> refreshGroups() }.show()
                                }.onFailure { showError(it) }
                            }
                        }
                    }
                }
                dialog.show()
            }
    }

    private fun showJoinDialog() {
        val input = editText("4 цифры", InputType.TYPE_CLASS_NUMBER)
        AlertDialog.Builder(this).setTitle("Вступить в группу").setView(input)
            .setNegativeButton("ОТМЕНА", null)
            .setPositiveButton("ПРИСОЕДИНИТЬСЯ", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val code = input.text.toString().trim()
                        if (!code.matches(Regex("\\d{4}"))) {
                            input.error = "Нужно ровно 4 цифры"
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        status.text = "Подключаюсь к группе…"
                        WorkAlertBackend.joinGroup(code) { result ->
                            runOnUiThread {
                                result.onSuccess {
                                    status.text = "Вы вступили в группу «${it.name}»."
                                    refreshGroups()
                                }.onFailure { showError(it) }
                            }
                        }
                    }
                }
                dialog.show()
            }
    }

    private fun showAdminOptions(group: WorkGroup) {
        val options = arrayOf("Переименовать группу", "Показать код подключения", "Изменить код приглашения", "Удалить группу")
        AlertDialog.Builder(this).setTitle(group.name).setItems(options) { _, which ->
            when (which) {
                0 -> {
                    val input = editText(group.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
                    AlertDialog.Builder(this).setTitle("Новое название").setView(input)
                        .setNegativeButton("ОТМЕНА", null).setPositiveButton("СОХРАНИТЬ") { _, _ ->
                            val name = input.text.toString().trim()
                            if (name.isNotBlank() && name.length <= 40) {
                                WorkAlertBackend.renameGroup(group.groupId, name) { result ->
                                    runOnUiThread { result.onSuccess { refreshGroups() }.onFailure { showError(it) } }
                                }
                            } else status.text = "Название должно содержать 1–40 символов."
                        }.show()
                }
                1 -> WorkAlertBackend.getGroupCode(group.groupId) { result ->
                    runOnUiThread {
                        result.onSuccess { code ->
                            AlertDialog.Builder(this).setTitle("Код подключения")
                                .setMessage("$code\n\nКод можно использовать повторно, пока администратор его не изменит.")
                                .setPositiveButton("OK", null).show()
                        }.onFailure { showError(it) }
                    }
                }
                2 -> confirm("Изменить код приглашения?", "Старый код перестанет работать. Новый код будет показан.") {
                    WorkAlertBackend.regenerateGroupCode(group.groupId) { result ->
                        runOnUiThread {
                            result.onSuccess { code ->
                                AlertDialog.Builder(this).setTitle("Новый код").setMessage(code)
                                    .setPositiveButton("OK", null).show()
                            }.onFailure { showError(it) }
                        }
                    }
                }
                3 -> confirm("Удалить группу «${group.name}»?", "Все участники будут отключены, а код приглашения станет недействительным.") {
                    WorkAlertBackend.deleteGroup(group.groupId) { result ->
                        runOnUiThread {
                            result.onSuccess { GroupNotifications.cancel(this, group.groupId); refreshGroups() }
                                .onFailure { showError(it) }
                        }
                    }
                }
            }
        }.show()
    }

    private fun confirm(title: String, message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("ОТМЕНА", null).setPositiveButton("ПОДТВЕРДИТЬ") { _, _ -> action() }.show()
    }

    private fun editText(hintText: String, type: Int) = EditText(this).apply {
        hint = hintText
        inputType = type
        setSingleLine(true)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.LTGRAY)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = GradientDrawable().apply {
            setColor(Color.rgb(42, 48, 58))
            cornerRadius = dp(10).toFloat()
        }
    }

    private fun label(value: String, size: Float, color: Int, gravityValue: Int) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = gravityValue
        }

    private fun makeButton(textValue: String, color: Int, action: () -> Unit) =
        TextView(this).apply {
            text = textValue
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(13).toFloat()
            }
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(52))
        }

    private fun showError(error: Throwable) {
        Log.e("WorkAlert", "Backend operation failed", error)
        status.text = error.localizedMessage ?: "Ошибка соединения. Попробуй ещё раз."
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object { private const val REQUEST_NOTIFICATIONS = 1001 }
}

object WorkAlertSession {
    private const val PREFS = "workalert_session"
    private const val KEY_ACTIVE = "session_active"
    private const val KEY_ORIGINAL_VOLUME = "original_alarm_volume"

    fun start(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        if (!prefs.getBoolean(KEY_ACTIVE, false)) {
            prefs.edit()
                .putInt(KEY_ORIGINAL_VOLUME, audio.getStreamVolume(android.media.AudioManager.STREAM_ALARM))
                .putBoolean(KEY_ACTIVE, true).apply()
        }
        try {
            audio.setStreamVolume(
                android.media.AudioManager.STREAM_ALARM,
                audio.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM), 0
            )
        } catch (_: SecurityException) {}
    }

    fun stop(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val previous = prefs.getInt(KEY_ORIGINAL_VOLUME, -1)
        if (previous >= 0) {
            try { audio.setStreamVolume(android.media.AudioManager.STREAM_ALARM, previous, 0) }
            catch (_: SecurityException) {}
        }
        prefs.edit().clear().apply()
    }
}
