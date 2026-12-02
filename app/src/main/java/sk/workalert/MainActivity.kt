package sk.workalert

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.IntentFilter
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.InputType
import android.text.style.ClickableSpan
import android.text.TextPaint
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.util.Log

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var groupsContainer: LinearLayout
    private lateinit var locationLabel: TextView
    private lateinit var groupsFrame: FrameLayout
    private lateinit var disableAllButton: TextView
    private lateinit var enableAllButton: TextView
    private var currentGroups: List<WorkGroup> = emptyList()
    private var activeFolderId: String? = null
    private var stateReceiverRegistered = false
    private val groupStateReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: android.content.Intent) {
            if (::groupsContainer.isInitialized) renderGroups(currentGroups)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeFolderId = savedInstanceState?.getString(KEY_ACTIVE_FOLDER)
            ?.takeIf { WorkAlertFolders.find(this, it) != null }
        maximizeAlarmVolumeOnOpen()
        GroupNotifications.createChannel(this)
        FirebaseBootstrap.start(this)
        requestNotificationPermissionIfNeeded()
        buildScreen()
        refreshGroups()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        activeFolderId?.let { outState.putString(KEY_ACTIVE_FOLDER, it) }
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android 13; retained for Android 8+ back navigation compatibility")
    override fun onBackPressed() {
        val folder = WorkAlertFolders.find(this, activeFolderId)
        if (folder != null) {
            activeFolderId = folder.parentId
            renderGroups(currentGroups)
            return
        }
        super.onBackPressed()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(GroupNotifications.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(groupStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            registerReceiver(groupStateReceiver, filter)
        }
        stateReceiverRegistered = true
    }

    override fun onStop() {
        if (stateReceiverRegistered) {
            unregisterReceiver(groupStateReceiver)
            stateReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::groupsContainer.isInitialized) refreshGroups()
    }

    private fun tr(slovak: String, russian: String) = WorkAlertLanguage.text(this, slovak, russian)
    private fun tr(slovak: String, russian: String, english: String) = WorkAlertLanguage.text(this, slovak, russian, english)

    private fun toggleLanguage() {
        WorkAlertLanguage.set(this, WorkAlertLanguage.nextLanguage(this))
        buildScreen()
        refreshGroups()
    }

    private fun showHelpDialog() {
        val guide = WorkAlertHelp.text(this).ifBlank {
            tr("Používateľská príručka nie je dostupná.", "Руководство пока недоступно.")
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(tr("WorkAlert — pomocník", "WorkAlert — справка"))
            .setMessage(guide)
            .setPositiveButton("OK", null)
            .create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51))
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(16).toFloat()
            })
            dialog.findViewById<TextView>(android.R.id.message)?.apply {
                setTextColor(Color.rgb(242, 245, 247))
                textSize = 14f
                setLineSpacing(dp(3).toFloat(), 1f)
                setPadding(dp(16), dp(8), dp(16), dp(16))
            }
        }
        dialog.show()
    }

    private fun showSignalSoundPicker(group: WorkGroup) {
        val soundIds = AlertTone.soundIds()
        val labels = soundIds.map { AlertTone.soundLabel(this, it) }.toTypedArray()
        val selected = soundIds.indexOf(AlertTone.selectedSound(this, group.groupId)).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(tr("Zvuk signálu: ${group.name}", "Звук сигнала: ${group.name}"))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                val soundId = soundIds[which]
                dialog.dismiss()
                AlertTone.playWithVibration(this, soundId)
                status.text = tr("Ukladám zvuk skupiny…", "Сохраняю звук группы…")
                WorkAlertBackend.setGroupSignalSound(group.groupId, soundId) { result ->
                    runOnUiThread {
                        result.onSuccess {
                            GroupNotifications.setSignalSound(this, group.groupId, soundId)
                            status.text = tr("Zvuk skupiny bol zmenený.", "Звук группы изменён.")
                            refreshGroups()
                        }.onFailure { showError(it) }
                    }
                }
            }
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА"), null)
            .show()
    }

    private fun maximizeAlarmVolumeOnOpen() {
        val audio = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val prefs = getSharedPreferences(PREFS_ALARM_VOLUME, Context.MODE_PRIVATE)
        try {
            if (!prefs.getBoolean(KEY_ALARM_VOLUME_ACTIVE, false)) {
                val original = audio.getStreamVolume(AudioManager.STREAM_ALARM)
                val saved = prefs.edit()
                    .putInt(KEY_ALARM_VOLUME_ORIGINAL, original)
                    .putBoolean(KEY_ALARM_VOLUME_ACTIVE, true)
                    .commit()
                if (!saved) {
                    Log.e("WorkAlertAudio", "Could not save the original alarm volume")
                    return
                }
            }
            audio.setStreamVolume(
                AudioManager.STREAM_ALARM,
                audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                0
            )
        } catch (error: Exception) {
            Log.e("WorkAlertAudio", "Could not maximize alarm volume", error)
        }
    }

    private fun restoreAlarmVolume() {
        val audio = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val prefs = getSharedPreferences(PREFS_ALARM_VOLUME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ALARM_VOLUME_ACTIVE, false)) return
        try {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val original = prefs.getInt(
                KEY_ALARM_VOLUME_ORIGINAL,
                audio.getStreamVolume(AudioManager.STREAM_ALARM)
            ).coerceIn(0, max)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, original, 0)
            prefs.edit()
                .remove(KEY_ALARM_VOLUME_ORIGINAL)
                .remove(KEY_ALARM_VOLUME_ACTIVE)
                .commit()
        } catch (error: Exception) {
            Log.e("WorkAlertAudio", "Could not restore alarm volume", error)
        }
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
            setBackgroundColor(Color.rgb(16, 24, 32))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val languageColor = Color.rgb(36, 52, 66)
        header.addView(weightedButton("SK / RU / EN", languageColor, 1f) {
            toggleLanguage()
        }.apply {
            contentDescription = WorkAlertLanguage.languageButtonDescription(this@MainActivity)
        })
        val titleBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        titleBlock.addView(label("WorkAlert 1.0", 22f, Color.rgb(242, 245, 247), Gravity.CENTER))
        titleBlock.addView(label("Created by Oleksandr Nedbailo", 10f, Color.rgb(169, 183, 194), Gravity.CENTER))
        header.addView(titleBlock, LinearLayout.LayoutParams(0, dp(52), 3f))
        header.addView(weightedButton("?", Color.rgb(36, 52, 66), 1f) {
            showHelpDialog()
        }.apply {
            contentDescription = tr("Pomocník", "Справка")
            textSize = 20f
        })
        root.addView(header)
        status = label(tr("Pripájam sa k serveru…", "Подключение к серверу…"), 14f, Color.rgb(169, 183, 194), Gravity.CENTER)
        status.setPadding(0, dp(8), 0, dp(14))
        root.addView(status)

        val entryButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        entryButtons.addView(weightedButton(tr("＋ VYTVORIŤ SKUPINU", "＋ СОЗДАТЬ ГРУППУ"), Color.rgb(99, 214, 155), 1f) {
            showCreateGroupDialog()
        }.apply { setTextColor(Color.rgb(16, 35, 26)); textSize = 12f })
        entryButtons.addView(weightedButton(tr("VSTÚPIŤ KÓDOM", "ВСТУПИТЬ ПО КОДУ"), Color.rgb(36, 52, 66), 1f) {
            showJoinDialog()
        }.apply { textSize = 12f })
        root.addView(entryButtons, LinearLayout.LayoutParams(-1, dp(52)))

        root.addView(makeButton(
            tr("＋ VYTVORIŤ PRIEČINOK", "＋ СОЗДАТЬ ПАПКУ", "＋ CREATE FOLDER"),
            Color.rgb(36, 52, 66)
        ) { showCreateFolderDialog(activeFolderId) }.apply {
            textSize = 12f
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(6)
        })

        locationLabel = label("", 16f, Color.rgb(242, 245, 247), Gravity.CENTER_VERTICAL or Gravity.START).apply {
            isSingleLine = true
            highlightColor = Color.TRANSPARENT
            setPadding(0, 0, dp(8), 0)
        }
        val locationScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(locationLabel, HorizontalScrollView.LayoutParams(-2, -1))
        }
        root.addView(locationScroll, LinearLayout.LayoutParams(-1, dp(36)).apply {
            topMargin = dp(22)
            bottomMargin = dp(8)
        })
        groupsFrame = FrameLayout(this)
        groupsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(40), 0, dp(40), 0)
        }
        groupsFrame.addView(groupsContainer, FrameLayout.LayoutParams(-1, -2))
        disableAllButton = makeNotificationToggle("×", false, false) {
            GroupNotifications.disableAll(this, currentGroups)
            status.text = tr("Oznámenia všetkých skupín sú vypnuté.", "Уведомления всех групп отключены.")
            renderGroups(currentGroups)
        }.apply { contentDescription = tr("Vypnúť oznámenia všetkých skupín", "Отключить уведомления всех групп") }
        enableAllButton = makeNotificationToggle("＋", true, true) {
            GroupNotifications.enableAll(this, currentGroups)
            status.text = tr("Oznámenia všetkých skupín sú zapnuté.", "Уведомления всех групп включены.")
            renderGroups(currentGroups)
        }.apply { contentDescription = tr("Zapnúť oznámenia všetkých skupín", "Включить уведомления всех групп") }
        groupsFrame.addView(disableAllButton, FrameLayout.LayoutParams(dp(32), -1, Gravity.START))
        groupsFrame.addView(enableAllButton, FrameLayout.LayoutParams(dp(32), -1, Gravity.END))
        root.addView(groupsFrame, LinearLayout.LayoutParams(-1, -2))


        root.addView(makeButton(tr("ZATVORIŤ VŠETKO", "ЗАКРЫТЬ ВСЁ", "CLOSE ALL"), Color.rgb(116, 63, 67)) {
            GroupNotifications.dismissAll(this)
            restoreAlarmVolume()
            finishAffinity()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        })

        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
    }

    private fun refreshGroups() {
        WorkAlertBackend.listGroups { result ->
            runOnUiThread {
                result.onSuccess { groups ->
                    status.text = if (groups.isEmpty()) tr("Vytvor skupinu alebo sa pripoj pomocou kódu.", "Создай группу или вступи по коду.") else tr("Skupiny: ${groups.size}", "Групп: ${groups.size}")
                    currentGroups = groups
                    GroupNotifications.sync(this, groups)
                    renderGroups(groups)
                }.onFailure {
                    status.text = tr("Nepodarilo sa načítať skupiny.", "Не удалось загрузить группы.")
                    showError(it)
                }
            }
        }
    }

    private fun renderGroups(groups: List<WorkGroup>) {
        if (WorkAlertFolders.find(this, activeFolderId) == null) activeFolderId = null
        updateLocationLabel()
        groupsContainer.removeAllViews()
        val folders = WorkAlertFolders.children(this, activeFolderId)
        val visibleGroups = WorkAlertFolders.groupsDirectlyIn(this, activeFolderId, groups)
        val itemCount = folders.size + visibleGroups.size
        if (itemCount == 0) {
            disableAllButton.visibility = View.GONE
            enableAllButton.visibility = View.GONE
            val emptyMessage = if (activeFolderId == null) {
                tr("Zatiaľ tu nie sú žiadne skupiny ani priečinky.", "Пока нет групп и папок.", "There are no groups or folders yet.")
            } else {
                tr("Priečinok je prázdny. Vytvor skupinu alebo podpriečinok.", "Папка пуста. Создай группу или вложенную папку.", "This folder is empty. Create a group or a subfolder.")
            }
            groupsContainer.addView(label(emptyMessage, 14f, Color.rgb(169, 183, 194), Gravity.CENTER))
            return
        }
        val showGlobalControls = groups.isNotEmpty()
        disableAllButton.visibility = if (showGlobalControls) View.VISIBLE else View.GONE
        enableAllButton.visibility = if (showGlobalControls) View.VISIBLE else View.GONE
        if (showGlobalControls) {
            val allEnabled = groups.all { GroupNotifications.isEnabled(this, it.groupId) }
            val allDisabled = groups.none { GroupNotifications.isEnabled(this, it.groupId) }
            styleNotificationToggle(disableAllButton, allDisabled, false)
            styleNotificationToggle(enableAllButton, allEnabled, true)
        }
        var index = 0
        folders.forEach { folder ->
            addFolderCard(folder, groups, ++index == itemCount)
        }
        visibleGroups.forEach { group ->
            addGroupCard(group, ++index == itemCount)
        }
    }

    private fun updateLocationLabel() {
        val path = WorkAlertFolders.path(this, activeFolderId)
        if (path.isEmpty()) {
            locationLabel.text = tr("Hlavné", "Главное", "Home")
            locationLabel.setTextColor(Color.rgb(242, 245, 247))
            locationLabel.movementMethod = null
            return
        }
        val text = SpannableStringBuilder()
        path.forEachIndexed { index, folder ->
            if (index > 0) text.append(" / ")
            val start = text.length
            text.append(folder.name)
            text.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    activeFolderId = folder.id
                    renderGroups(currentGroups)
                }

                override fun updateDrawState(ds: TextPaint) {
                    ds.color = if (index == path.lastIndex) Color.rgb(227, 180, 78) else Color.rgb(169, 183, 194)
                    ds.isUnderlineText = false
                }
            }, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        locationLabel.text = text
        locationLabel.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        locationLabel.setTextColor(Color.rgb(169, 183, 194))
    }

    private fun addFolderCard(folder: WorkAlertFolder, groups: List<WorkGroup>, isLast: Boolean) {
        val folderGroups = WorkAlertFolders.groupsInTree(this, folder.id, groups)
        val allEnabled = folderGroups.isNotEmpty() && folderGroups.all { GroupNotifications.isEnabled(this, it.groupId) }
        val allDisabled = folderGroups.isNotEmpty() && folderGroups.none { GroupNotifications.isEnabled(this, it.groupId) }
        val card = newCard()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(makeNotificationToggle("×", allDisabled, false) {
            GroupNotifications.setEnabledForGroups(this, folderGroups, false)
            renderGroups(currentGroups)
        }.apply {
            isEnabled = folderGroups.isNotEmpty()
            alpha = if (folderGroups.isEmpty()) 0.55f else 1f
            contentDescription = tr("Vypnúť oznámenia priečinka", "Отключить уведомления папки", "Disable folder notifications")
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(4) }
        })
        val title = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        title.addView(label("📁", 17f, Color.rgb(227, 180, 78), Gravity.CENTER).apply { setPadding(0, 0, dp(6), 0) })
        title.addView(label(folder.name, 18f, Color.rgb(227, 180, 78), Gravity.CENTER).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        header.addView(title, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        })
        header.addView(makeNotificationToggle("＋", allEnabled, true) {
            GroupNotifications.setEnabledForGroups(this, folderGroups, true)
            renderGroups(currentGroups)
        }.apply {
            isEnabled = folderGroups.isNotEmpty()
            alpha = if (folderGroups.isEmpty()) 0.55f else 1f
            contentDescription = tr("Zapnúť oznámenia priečinka", "Включить уведомления папки", "Enable folder notifications")
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginStart = dp(4) }
        })
        card.addView(header)
        card.setOnClickListener {
            activeFolderId = folder.id
            renderGroups(currentGroups)
        }
        groupsContainer.addView(card, cardLayoutParams(isLast))
    }

    private fun addGroupCard(group: WorkGroup, isLast: Boolean) {
        val card = newCard()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val notificationsEnabled = GroupNotifications.isEnabled(this, group.groupId)
        header.addView(makeNotificationToggle("×", !notificationsEnabled, false) {
            GroupNotifications.dismiss(this, group.groupId)
            status.text = tr("Oznámenia skupiny sú vypnuté.", "Уведомления группы отключены.")
            renderGroups(currentGroups)
        }.apply {
            contentDescription = tr("Zatvoriť oznámenie", "Закрыть уведомление")
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(4) }
        })
        val titleBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        titleBlock.addView(label(group.name, 18f, Color.rgb(99, 214, 155), Gravity.CENTER))
        titleBlock.addView(label(if (group.isAdmin) tr("Správca", "Администратор") else tr("Člen", "Участник"), 12f, Color.rgb(169, 183, 194), Gravity.CENTER).apply {
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(titleBlock, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        })
        header.addView(makeNotificationToggle("＋", notificationsEnabled, true) {
            GroupNotifications.setEnabled(this, group.groupId, true, group.name)
            status.text = tr("Oznámenia skupiny sú zapnuté.", "Уведомления группы включены.")
            renderGroups(currentGroups)
        }.apply {
            contentDescription = tr("Zapnúť oznámenie skupiny", "Включить уведомления группы")
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginStart = dp(4) }
        })
        card.addView(header)
        val signalStatus = GroupNotifications.signalStatus(this, group.groupId)
        val responseEnabled = signalStatus in setOf("pending", "yes", "no")
        val idleColor = Color.rgb(36, 52, 66)
        val noColor = if (signalStatus == "no") Color.rgb(212, 72, 72) else idleColor
        val yesColor = if (signalStatus == "yes") Color.rgb(99, 214, 155) else idleColor
        val signalColor = if (responseEnabled) Color.rgb(227, 180, 78) else Color.rgb(183, 65, 75)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        controls.addView(fixedActionButton(tr("NIE", "НЕТ"), noColor) {
            if (responseEnabled) answerGroupSignal(group, "no")
        }.apply { isEnabled = responseEnabled })
        controls.addView(weightedButton(group.name.uppercase(), signalColor, 1f) {
            AlertTone.vibrateOnly(this)
            status.text = tr("Odosielam signál: ${group.name}…", "Отправляю сигнал: ${group.name}…")
            WorkAlertBackend.sendGroupSignal(group.groupId) { result ->
                runOnUiThread {
                    result.onSuccess { status.text = tr("Signál bol odoslaný skupine „${group.name}“.", "Сигнал отправлен группе «${group.name}».") }
                        .onFailure { showError(it) }
                }
            }
        })
        controls.addView(fixedActionButton(tr("ÁNO", "ДА"), yesColor) {
            if (responseEnabled) answerGroupSignal(group, "yes")
        }.apply { isEnabled = responseEnabled })
        card.addView(controls, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) })
        card.addView(makeButton(tr("SPRÁVA SKUPINY", "УПРАВЛЕНИЕ ГРУППОЙ", "GROUP MANAGEMENT"), Color.rgb(36, 52, 66)) {
            if (group.isAdmin) showAdminOptions(group) else showMemberOptions(group)
        }.apply {
            contentDescription = tr("Správa skupiny", "Управление группой", "Group management")
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        })
        groupsContainer.addView(card, cardLayoutParams(isLast))
    }

    private fun newCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = GradientDrawable().apply {
            setColor(Color.rgb(27, 40, 51))
            setStroke(dp(1), Color.rgb(64, 84, 99))
            cornerRadius = dp(14).toFloat()
        }
    }

    private fun cardLayoutParams(isLast: Boolean) = LinearLayout.LayoutParams(-1, -2).apply {
        bottomMargin = if (isLast) 0 else dp(12)
    }

    private fun fixedActionButton(text: String, color: Int, action: () -> Unit) =
        makeButton(text, color, action).apply {
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
        }

    private fun moveToFolderLabel(folder: WorkAlertFolder) =
        WorkAlertFolders.path(this, folder.id).joinToString(" / ") { it.name }

    private fun showCreateFolderDialog(parentId: String?, groupToMove: WorkGroup? = null) {
        val input = editText(tr("Názov priečinka", "Название папки", "Folder name"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        val dialog = AlertDialog.Builder(this).setTitle(tr("Nový priečinok", "Новая папка", "New folder"))
            .setView(input)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
            .setPositiveButton(tr("VYTVORIŤ", "СОЗДАТЬ", "CREATE"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isBlank() || name.length > 40) {
                    input.error = tr("Zadajte názov do 40 znakov.", "Введите название до 40 символов.", "Enter a name of up to 40 characters.")
                    return@setOnClickListener
                }
                val folder = WorkAlertFolders.create(this, name, parentId)
                if (folder == null) {
                    input.error = tr("Priečinok sa nepodarilo vytvoriť.", "Не удалось создать папку.", "Could not create the folder.")
                    return@setOnClickListener
                }
                groupToMove?.let { WorkAlertFolders.moveGroup(this, it.groupId, folder.id) }
                dialog.dismiss()
                renderGroups(currentGroups)
            }
        }
        dialog.show()
    }

    private fun showMoveGroupDialog(group: WorkGroup) {
        val sourceFolderId = WorkAlertFolders.groupFolder(this, group.groupId)
        val labels = mutableListOf<String>()
        val destinations = mutableListOf<String?>()
        if (sourceFolderId != null) {
            labels.add(tr("Na hlavnú obrazovku", "На главный экран", "Main screen"))
            destinations.add(null)
        }
        WorkAlertFolders.all(this).filter { it.id != sourceFolderId }.forEach { folder ->
            labels.add(moveToFolderLabel(folder))
            destinations.add(folder.id)
        }
        val createFolderLabel = tr("＋ Vytvoriť nový priečinok", "＋ Создать новую папку", "＋ Create a new folder")
        labels.add(createFolderLabel)
        destinations.add(null)
        showDarkChoiceDialog(
            tr("Presunúť skupinu „${group.name}“", "Переместить группу «${group.name}»", "Move group \"${group.name}\""),
            labels.toTypedArray()
        ) { which ->
            if (which == labels.lastIndex) showCreateFolderDialog(activeFolderId, group)
            else {
                WorkAlertFolders.moveGroup(this, group.groupId, destinations[which])
                renderGroups(currentGroups)
            }
        }
    }

    private fun showGroupLeaveConfirmation(group: WorkGroup) {
        confirm(
            tr("Opustiť skupinu „${group.name}“?", "Покинуть группу «${group.name}»?", "Leave group \"${group.name}\"?"),
            tr("Oznámenie tejto skupiny bude odstránené.", "Уведомление этой группы будет удалено.", "This group's notification will be removed.")
        ) {
            WorkAlertBackend.leaveGroup(group.groupId) { result ->
                runOnUiThread {
                    result.onSuccess {
                        WorkAlertFolders.removeGroup(this, group.groupId)
                        GroupNotifications.cancel(this, group.groupId)
                        refreshGroups()
                    }.onFailure { showError(it) }
                }
            }
        }
    }

    private fun showMemberOptions(group: WorkGroup) {
        showDarkChoiceDialog(
            tr("Správa skupiny", "Управление группой", "Group management") + " · ${group.name}",
            arrayOf(
                tr("Opustiť skupinu", "Покинуть группу", "Leave group"),
                tr("Presunúť", "Переместить", "Move")
            )
        ) { which ->
            if (which == 0) showGroupLeaveConfirmation(group) else showMoveGroupDialog(group)
        }
    }

    private fun showDarkChoiceDialog(title: String, options: Array<String>, onSelected: (Int) -> Unit) {
        val dialog = AlertDialog.Builder(this).setTitle(title).setItems(options) { _, which -> onSelected(which) }.create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51))
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(14).toFloat()
            })
            dialog.listView.apply {
                setBackgroundColor(Color.rgb(27, 40, 51))
                divider = null
                dividerHeight = 0
                setPadding(dp(12), dp(6), dp(12), dp(8))
                post {
                    for (index in 0 until childCount) {
                        (getChildAt(index) as? TextView)?.apply {
                            setTextColor(Color.rgb(242, 245, 247))
                            textSize = 15f
                            minHeight = dp(48)
                            setPadding(dp(14), dp(8), dp(14), dp(8))
                            background = GradientDrawable().apply {
                                setColor(Color.rgb(36, 52, 66))
                                setStroke(dp(1), Color.rgb(64, 84, 99))
                                cornerRadius = dp(10).toFloat()
                            }
                        }
                    }
                }
            }
        }
        dialog.show()
    }

    private fun makeNotificationToggle(symbol: String, highlighted: Boolean, plus: Boolean, action: () -> Unit) =
        TextView(this).apply {
            text = symbol
            textSize = if (plus) 21f else 23f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(242, 245, 247))
            isClickable = true
            isFocusable = true
            setPadding(dp(2), dp(4), dp(2), dp(4))
            styleNotificationToggle(this, highlighted, plus)
            setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); action() }
        }

    private fun styleNotificationToggle(button: TextView, highlighted: Boolean, plus: Boolean) {
        val accent = if (plus) Color.rgb(99, 214, 155) else Color.rgb(212, 72, 72)
        val base = if (highlighted) {
            Color.argb(if (plus) 74 else 78, Color.red(accent), Color.green(accent), Color.blue(accent))
        } else Color.rgb(36, 52, 66)
        button.background = GradientDrawable().apply {
            setColor(base)
            setStroke(dp(if (highlighted) 2 else 1), if (highlighted) accent else Color.rgb(64, 84, 99))
            cornerRadius = dp(13).toFloat()
        }
        button.elevation = if (highlighted) dp(4).toFloat() else 0f
    }

    private fun weightedButton(text: String, color: Int, weight: Float, action: () -> Unit) =
        makeButton(text, color, action).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), weight).apply {
                val gap = dp(4)
                marginStart = gap
                marginEnd = gap
            }
        }

    private fun answerGroupSignal(group: WorkGroup, answer: String) {
        val eventId = GroupNotifications.currentEventId(this, group.groupId) ?: return
        status.text = if (answer == "yes") tr("Odpovedám: áno…", "Отвечаю: да…") else tr("Odpovedám: nie…", "Отвечаю: нет…")
        GroupNotifications.answerSignal(this, group.groupId, group.name, eventId, answer) { result ->
            runOnUiThread {
                result.onSuccess {
                    status.text = if (answer == "yes") tr("Odpoveď: áno.", "Ответ: да.") else tr("Odpoveď: nie.", "Ответ: нет.")
                }.onFailure { showError(it) }
            }
        }
    }

    private fun showCreateGroupDialog() {
        val destinationFolderId = activeFolderId
        val input = editText(tr("Názov skupiny", "Название группы"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        AlertDialog.Builder(this).setTitle(tr("Nová skupina", "Новая группа")).setView(input)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА"), null)
            .setPositiveButton(tr("VYTVORIŤ", "СОЗДАТЬ"), null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val name = input.text.toString().trim()
                        if (name.isBlank() || name.length > 40) {
                            input.error = tr("Zadajte názov s dĺžkou najviac 40 znakov", "Введите название до 40 символов")
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        status.text = tr("Vytváram skupinu…", "Создаю группу…")
                        WorkAlertBackend.createGroup(name) { result ->
                            runOnUiThread {
                                result.onSuccess { (group, code) ->
                                    WorkAlertFolders.moveGroup(this, group.groupId, destinationFolderId)
                                    AlertDialog.Builder(this).setTitle(tr("Skupina bola vytvorená", "Группа создана"))
                                        .setMessage(tr("Skupina: ${group.name}\nPozývací kód: $code\n\nKód môžeš používať opakovane, kým ho správca nezmení.", "Группа: ${group.name}\nКод приглашения: $code\n\nСохрани код. Его можно использовать повторно, пока администратор его не изменит."))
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
        val input = editText(tr("4 číslice", "4 цифры"), InputType.TYPE_CLASS_NUMBER)
        AlertDialog.Builder(this).setTitle(tr("Vstúpiť do skupiny", "Вступить в группу")).setView(input)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА"), null)
            .setPositiveButton(tr("PRIPOJIŤ SA", "ПРИСОЕДИНИТЬСЯ"), null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val code = input.text.toString().trim()
                        if (!code.matches(Regex("\\d{4}"))) {
                            input.error = tr("Zadajte presne 4 číslice", "Нужно ровно 4 цифры")
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        val destinationFolderId = activeFolderId
                        status.text = tr("Pripájam sa ku skupine…", "Подключаюсь к группе…")
                        WorkAlertBackend.joinGroup(code) { result ->
                            runOnUiThread {
                                result.onSuccess {
                                    WorkAlertFolders.moveGroup(this, it.groupId, destinationFolderId)
                                    status.text = tr("Pripojili ste sa ku skupine „${it.name}“.", "Вы вступили в группу «${it.name}».")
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
        val currentSound = AlertTone.selectedSound(this, group.groupId)
        val options = arrayOf(
            tr("Premenovať skupinu", "Переименовать группу"),
            tr("Zmeniť pozývací kód", "Изменить код приглашения"),
            tr("Odstrániť skupinu", "Удалить группу"),
            tr("Zvuk signálu: ${AlertTone.soundLabel(this, currentSound)}", "Звук сигнала: ${AlertTone.soundLabel(this, currentSound)}"),
            tr("Presunúť", "Переместить", "Move")
        )
        val titleBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(10), dp(16), dp(8))
        }
        titleBar.addView(label(group.name, 20f, Color.rgb(99, 214, 155), Gravity.START), LinearLayout.LayoutParams(0, -2, 1f))
        val codeLabel = label(tr("KÓD: …", "КОД: …"), 12f, Color.rgb(99, 214, 155), Gravity.END).apply {
            maxLines = 1
            contentDescription = tr("Pripájací kód skupiny", "Код подключения группы")
        }
        titleBar.addView(codeLabel, LinearLayout.LayoutParams(-2, -2))

        val dialog = AlertDialog.Builder(this).setCustomTitle(titleBar).setItems(options) { _, which ->
            when (which) {
                0 -> {
                    val input = editText(group.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
                    AlertDialog.Builder(this).setTitle(tr("Nový názov", "Новое название")).setView(input)
                        .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА"), null).setPositiveButton(tr("ULOŽIŤ", "СОХРАНИТЬ")) { _, _ ->
                            val name = input.text.toString().trim()
                            if (name.isNotBlank() && name.length <= 40) {
                                WorkAlertBackend.renameGroup(group.groupId, name) { result ->
                                    runOnUiThread { result.onSuccess { refreshGroups() }.onFailure { showError(it) } }
                                }
                            } else status.text = tr("Názov musí mať 1 až 40 znakov.", "Название должно содержать 1–40 символов.")
                        }.show()
                }
                1 -> confirm(tr("Zmeniť pozývací kód?", "Изменить код приглашения?"), tr("Starý kód prestane platiť. Zobrazí sa nový kód.", "Старый код перестанет работать. Новый код будет показан.")) {
                    WorkAlertBackend.regenerateGroupCode(group.groupId) { result ->
                        runOnUiThread {
                            result.onSuccess { code ->
                                AlertDialog.Builder(this).setTitle(tr("Nový kód", "Новый код")).setMessage(code)
                                    .setPositiveButton("OK", null).show()
                            }.onFailure { showError(it) }
                        }
                    }
                }
                2 -> confirm(tr("Odstrániť skupinu „${group.name}“?", "Удалить группу «${group.name}»?"), tr("Všetci členovia budú odpojení a pozývací kód prestane platiť.", "Все участники будут отключены, а код приглашения станет недействительным.")) {
                    WorkAlertBackend.deleteGroup(group.groupId) { result ->
                        runOnUiThread {
                            result.onSuccess { WorkAlertFolders.removeGroup(this, group.groupId); GroupNotifications.cancel(this, group.groupId); refreshGroups() }
                                .onFailure { showError(it) }
                        }
                    }
                }
                3 -> showSignalSoundPicker(group)
                4 -> showMoveGroupDialog(group)
            }
        }.create()
dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51))
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(16).toFloat()
            })
            dialog.listView.apply {
                setBackgroundColor(Color.rgb(27, 40, 51))
                divider = null
                dividerHeight = 0
                setPadding(dp(12), dp(4), dp(12), dp(10))
                clipToPadding = false
                setCacheColorHint(Color.TRANSPARENT)
                post {
                    for (index in 0 until childCount) {
                        (getChildAt(index) as? TextView)?.apply {
                            setTextColor(Color.rgb(242, 245, 247))
                            textSize = 15f
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(16), dp(10), dp(16), dp(10))
                            minHeight = dp(48)
                            background = GradientDrawable().apply {
                                setColor(Color.rgb(36, 52, 66))
                                setStroke(dp(1), Color.rgb(64, 84, 99))
                                cornerRadius = dp(10).toFloat()
                            }
                        }
                    }
                }
            }
            WorkAlertBackend.getGroupCode(group.groupId) { result ->
                runOnUiThread {
                    result.onSuccess { code -> codeLabel.text = tr("KÓD: $code", "КОД: $code") }
                        .onFailure { codeLabel.text = tr("KÓD: —", "КОД: —") }
                }
            }
        }
        dialog.show()
    }
    private fun confirm(title: String, message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА"), null).setPositiveButton(tr("POTVRDIŤ", "ПОДТВЕРДИТЬ")) { _, _ -> action() }.show()
    }

    private fun editText(hintText: String, type: Int) = EditText(this).apply {
        hint = hintText
        inputType = type
        setSingleLine(true)
        setTextColor(Color.rgb(242, 245, 247))
        setHintTextColor(Color.rgb(169, 183, 194))
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = GradientDrawable().apply {
            setColor(Color.rgb(36, 52, 66))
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
            setTextColor(Color.rgb(242, 245, 247))
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(color)
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(13).toFloat()
            }
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                        view.animate().cancel()
                        view.animate().alpha(0.78f).scaleX(0.97f).scaleY(0.97f).setDuration(60L).start()
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        view.animate().cancel()
                        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(110L).start()
                    }
                }
                false
            }
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(52))
        }

    private fun showError(error: Throwable) {
        Log.e("WorkAlert", "Backend operation failed", error)
        status.text = tr("Chyba spojenia. Skús to znova.", "Ошибка соединения. Попробуй ещё раз.")
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_NOTIFICATIONS = 1001
        private const val KEY_ACTIVE_FOLDER = "active_folder_id"
        private const val PREFS_ALARM_VOLUME = "workalert_alarm_volume"
        private const val KEY_ALARM_VOLUME_ACTIVE = "alarm_volume_active"
        private const val KEY_ALARM_VOLUME_ORIGINAL = "alarm_volume_original"
    }
}













