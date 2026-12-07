package sk.workalert

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.IntentFilter
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var groupsContainer: LinearLayout
    private lateinit var locationLabel: TextView
    private lateinit var groupsFrame: FrameLayout
    private lateinit var disableAllButton: TextView
    private lateinit var enableAllButton: TextView
    private var currentGroups: List<WorkGroup> = emptyList()
    private val signalTapHandler = Handler(Looper.getMainLooper())
    private val pendingSignalTaps = mutableMapOf<String, Pair<String, Runnable>>()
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

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::groupsContainer.isInitialized) refreshGroups()
    }

    private fun consumePendingMessageIntent() {
        val message = intent?.getStringExtra(GroupNotifications.EXTRA_PREVIEW_MESSAGE) ?: return
        val groupName = intent?.getStringExtra(GroupNotifications.EXTRA_PREVIEW_GROUP_NAME).orEmpty().ifBlank { "WorkAlert" }
        intent?.removeExtra(GroupNotifications.EXTRA_PREVIEW_MESSAGE)
        intent?.removeExtra(GroupNotifications.EXTRA_PREVIEW_GROUP_NAME)
        showMessagePreview(groupName, message)
    }

    private fun showMessagePreview(groupName: String, message: String) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(groupName)
            .setMessage(message)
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
                textSize = 16f
                setLineSpacing(dp(4).toFloat(), 1f)
                setPadding(dp(18), dp(12), dp(18), dp(16))
            }
        }
        dialog.show()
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
        val dialog = AlertDialog.Builder(this)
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
            .create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51))
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(16).toFloat()
            })
            styleDarkChoiceList(dialog.listView)
        }
        dialog.show()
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
            addView(locationLabel, FrameLayout.LayoutParams(-2, -1))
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
            val scopedGroups = groupsInCurrentScope()
            GroupNotifications.setEnabledForGroups(this, scopedGroups, false)
            status.text = if (activeFolderId == null) {
                tr("Oznámenia všetkých skupín a priečinkov sú vypnuté.", "Уведомления всех групп и папок отключены.", "Notifications in all groups and folders are off.")
            } else {
                val folderName = WorkAlertFolders.find(this, activeFolderId)?.name.orEmpty()
                tr("Oznámenia v priečinku „$folderName“ sú vypnuté.", "Уведомления в папке «$folderName» отключены.", "Notifications in folder “$folderName” are off.")
            }
            renderGroups(currentGroups)
        }.apply { contentDescription = tr("Vypnúť oznámenia v tomto priečinku a podpriečinkoch", "Отключить уведомления в этой папке и подпапках", "Disable notifications in this folder and subfolders") }
        enableAllButton = makeNotificationToggle("＋", true, true) {
            val scopedGroups = groupsInCurrentScope()
            GroupNotifications.setEnabledForGroups(this, scopedGroups, true)
            status.text = if (activeFolderId == null) {
                tr("Oznámenia všetkých skupín a priečinkov sú zapnuté.", "Уведомления всех групп и папок включены.", "Notifications in all groups and folders are on.")
            } else {
                val folderName = WorkAlertFolders.find(this, activeFolderId)?.name.orEmpty()
                tr("Oznámenia v priečinku „$folderName“ sú zapnuté.", "Уведомления в папке «$folderName» включены.", "Notifications in folder “$folderName” are on.")
            }
            renderGroups(currentGroups)
        }.apply { contentDescription = tr("Zapnúť oznámenia v tomto priečinku a podpriečinkoch", "Включить уведомления в этой папке и подпапках", "Enable notifications in this folder and subfolders") }
        groupsFrame.addView(disableAllButton, FrameLayout.LayoutParams(dp(32), -1, Gravity.START))
        groupsFrame.addView(enableAllButton, FrameLayout.LayoutParams(dp(32), -1, Gravity.END))
        root.addView(groupsFrame, LinearLayout.LayoutParams(-1, -2))


        root.addView(makeButton(
            tr("ZAVRIEŤ VŠETKY UPOZORNENIA A UKONČIŤ", "ЗАКРЫТЬ ВСЕ УВЕДОМЛЕНИЯ И ВЫЙТИ", "CLOSE ALL NOTIFICATIONS & EXIT"),
            Color.rgb(116, 63, 67)
        ) {
            saveNotificationSelection()
            GroupNotifications.disableAll(this, currentGroups)
            restoreAlarmVolume()
            finishAffinity()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
            textSize = 12f
        })
        root.addView(makeButton(
            tr("OBNOVIŤ PREDCHÁDZAJÚCI VÝBER", "ВОССТАНОВИТЬ ПРЕДЫДУЩИЙ НАБОР", "RESTORE PREVIOUS SELECTION"),
            Color.rgb(36, 52, 66)
        ) {
            restoreNotificationSelection()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
            textSize = 12f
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
                    consumePendingMessageIntent()
                }.onFailure {
                    status.text = tr("Nepodarilo sa načítať skupiny.", "Не удалось загрузить группы.")
                    showError(it)
                }
            }
        }
    }

    private fun saveNotificationSelection() {
        val prefs = getSharedPreferences(PREFS_NOTIFICATION_SELECTION, Context.MODE_PRIVATE)
        if (currentGroups.isEmpty() && prefs.getBoolean(KEY_HAS_NOTIFICATION_SELECTION, false)) return
        val snapshot = JSONArray()
        currentGroups.forEach { group ->
            snapshot.put(JSONObject()
                .put("groupId", group.groupId)
                .put("enabled", GroupNotifications.isEnabled(this, group.groupId)))
        }
        prefs.edit()
            .putString(KEY_NOTIFICATION_SELECTION, snapshot.toString())
            .putBoolean(KEY_HAS_NOTIFICATION_SELECTION, true)
            .apply()
    }

    private fun restoreNotificationSelection() {
        val prefs = getSharedPreferences(PREFS_NOTIFICATION_SELECTION, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_NOTIFICATION_SELECTION, false)) {
            status.text = tr("Zatiaľ nebol uložený výber oznámení.", "Предыдущий набор уведомлений ещё не сохранён.", "No notification selection has been saved yet.")
            return
        }
        val states = try {
            val array = JSONArray(prefs.getString(KEY_NOTIFICATION_SELECTION, "[]") ?: "[]")
            buildMap<String, Boolean> {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val groupId = item.optString("groupId").takeIf { it.isNotBlank() } ?: continue
                    put(groupId, item.optBoolean("enabled", false))
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
        var restoredCount = 0
        currentGroups.forEach { group ->
            val enabled = states[group.groupId] ?: return@forEach
            GroupNotifications.setEnabled(this, group.groupId, enabled, group.name)
            restoredCount++
        }
        status.text = if (restoredCount == 0) {
            tr("Z uloženého výberu sa nenašli žiadne aktuálne skupiny.", "В сохранённом наборе нет текущих групп.", "No current groups were found in the saved selection.")
        } else {
            tr("Predchádzajúci výber oznámení bol obnovený.", "Предыдущий набор уведомлений восстановлен.", "The previous notification selection has been restored.")
        }
        renderGroups(currentGroups)
    }

    private fun renderGroups(groups: List<WorkGroup>) {
        if (WorkAlertFolders.find(this, activeFolderId) == null) activeFolderId = null
        updateLocationLabel()
        groupsContainer.removeAllViews()
        val collator = Collator.getInstance(Locale.forLanguageTag(WorkAlertLanguage.language(this))).apply {
            strength = Collator.SECONDARY
        }
        val folders = WorkAlertFolders.children(this, activeFolderId)
            .sortedWith { first, second -> collator.compare(first.name, second.name) }
        val visibleGroups = WorkAlertFolders.groupsDirectlyIn(this, activeFolderId, groups)
            .sortedWith { first, second -> collator.compare(first.name, second.name) }
        val itemCount = folders.size + visibleGroups.size
        if (itemCount == 0) {
            disableAllButton.visibility = View.INVISIBLE
            enableAllButton.visibility = View.INVISIBLE
            val emptyMessage = if (activeFolderId == null) {
                tr("Zatiaľ tu nie sú žiadne skupiny ani priečinky.", "Пока нет групп и папок.", "There are no groups or folders yet.")
            } else {
                tr("Priečinok je prázdny. Vytvor skupinu alebo podpriečinok.", "Папка пуста. Создай группу или вложенную папку.", "This folder is empty. Create a group or a subfolder.")
            }
            groupsContainer.addView(label(emptyMessage, 14f, Color.rgb(169, 183, 194), Gravity.CENTER))
            return
        }
        val scopedGroups = groupsInCurrentScope(groups)
        val showGlobalControls = scopedGroups.isNotEmpty()
        val showSideControls = showGlobalControls && itemCount > 1
        disableAllButton.visibility = if (showSideControls) View.VISIBLE else View.INVISIBLE
        enableAllButton.visibility = if (showSideControls) View.VISIBLE else View.INVISIBLE
        if (showGlobalControls) {
            val allEnabled = scopedGroups.all { GroupNotifications.isEnabled(this, it.groupId) }
            val allDisabled = scopedGroups.none { GroupNotifications.isEnabled(this, it.groupId) }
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

    private fun groupsInCurrentScope(groups: List<WorkGroup> = currentGroups): List<WorkGroup> =
        activeFolderId?.let { WorkAlertFolders.groupsInTree(this, it, groups) } ?: groups

    private fun updateLocationLabel() {
        val path = WorkAlertFolders.path(this, activeFolderId)
        if (path.isEmpty()) {
            locationLabel.text = tr("Hlavné", "Главное", "Home")
            locationLabel.setTextColor(Color.rgb(242, 245, 247))
            locationLabel.movementMethod = null
            return
        }
        locationLabel.text = folderBreadcrumb(activeFolderId) { destination ->
            activeFolderId = destination
            renderGroups(currentGroups)
        }
        locationLabel.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        locationLabel.setTextColor(Color.rgb(169, 183, 194))
    }

    private fun folderBreadcrumb(folderId: String?, onNavigate: (String?) -> Unit): SpannableStringBuilder {
        val path = WorkAlertFolders.path(this, folderId)
        val segments = mutableListOf<Pair<String, String?>>(tr("Hlavné", "Главное", "Home") to null)
        path.forEach { segments.add(it.name to it.id) }
        val text = SpannableStringBuilder()
        segments.forEachIndexed { index, (name, destinationId) ->
            if (index > 0) text.append(" / ")
            val start = text.length
            text.append(name)
            text.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    onNavigate(destinationId)
                }

                override fun updateDrawState(ds: TextPaint) {
                    ds.color = if (destinationId != null && destinationId == folderId) {
                        Color.rgb(227, 180, 78)
                    } else {
                        Color.rgb(169, 183, 194)
                    }
                    ds.isUnderlineText = false
                }
            }, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return text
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
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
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
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
        })
        card.addView(header, LinearLayout.LayoutParams(-1, dp(52)).apply {
            marginStart = -dp(4)
            marginEnd = -dp(4)
        })
        card.addView(makeButton(tr("SPRÁVA PRIEČINKA", "УПРАВЛЕНИЕ ПАПКОЙ", "FOLDER MANAGEMENT"), Color.rgb(36, 52, 66)) {
            showFolderOptions(folder)
        }.apply {
            contentDescription = tr("Správa priečinka", "Управление папкой", "Folder management")
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        })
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
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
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
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
        })
        card.addView(header, LinearLayout.LayoutParams(-1, dp(52)).apply {
            marginStart = -dp(4)
            marginEnd = -dp(4)
        })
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
        if (group.cardType == "message") {
            val resetEventId = GroupNotifications.currentEventId(this, group.groupId)
            if (responseEnabled && !resetEventId.isNullOrBlank()) {
                controls.addView(fixedActionButton("↺", idleColor) {
                    GroupNotifications.clearSignal(this, group.groupId, group.name, resetEventId) { result ->
                        runOnUiThread {
                            result.onSuccess { renderGroups(currentGroups) }.onFailure { showError(it) }
                        }
                    }
                }.apply {
                    contentDescription = tr("Zrušiť správu", "Сбросить сообщение", "Reset message")
                })
            }
        }
        controls.addView(fixedActionButton(tr("NIE", "НЕТ"), noColor) {
            if (responseEnabled) answerGroupSignal(group, "no")
        }.apply { isEnabled = responseEnabled })
        val messageText = if (group.cardType == "message" && responseEnabled) GroupNotifications.currentMessage(this, group.groupId) else null
        val centralLabel = messageText?.takeIf { it.isNotBlank() } ?: group.name.uppercase()
        controls.addView(weightedButton(centralLabel, signalColor, 1f) {
            handleSignalButtonTap(group)
        }.apply { isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.END; textSize = if (messageText != null && messageText.length > 18) 12f else 14f })
        controls.addView(fixedActionButton(tr("ÁNO", "ДА"), yesColor) {
            if (responseEnabled) answerGroupSignal(group, "yes")
        }.apply { isEnabled = responseEnabled })
        card.addView(controls, LinearLayout.LayoutParams(-1, dp(52)).apply {
            marginStart = -dp(4)
            marginEnd = -dp(4)
            topMargin = dp(8)
        })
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

    private fun showCreateFolderDialog(parentId: String?, groupToMove: WorkGroup? = null) {
        val input = editText(tr("Názov priečinka", "Название папки", "Folder name"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        val dialog = AlertDialog.Builder(this).setTitle(tr("Nový priečinok", "Новая папка", "New folder"))
            .setView(dialogInputView(input))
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

    private fun showFolderOptions(folder: WorkAlertFolder) {
        showDarkChoiceDialog(
            tr("Správa priečinka", "Управление папкой", "Folder management") + " · ${folder.name}",
            arrayOf(
                tr("Premenovať priečinok", "Переименовать папку", "Rename folder"),
                tr("Presunúť priečinok", "Переместить папку", "Move folder"),
                tr("Odstrániť priečinok", "Удалить папку", "Delete folder")
            )
        ) { which ->
            when (which) {
                0 -> showRenameFolderDialog(folder)
                1 -> showMoveFolderDialog(folder)
                2 -> showDeleteFolderDialog(folder)
            }
        }
    }

    private fun showRenameFolderDialog(folder: WorkAlertFolder) {
        val input = editText(folder.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        val dialog = AlertDialog.Builder(this).setTitle(tr("Premenovať priečinok", "Переименовать папку", "Rename folder"))
            .setView(dialogInputView(input))
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
            .setPositiveButton(tr("ULOŽIŤ", "СОХРАНИТЬ", "SAVE"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isBlank() || name.length > 40) {
                    input.error = tr("Zadajte názov do 40 znakov.", "Введите название до 40 символов.", "Enter a name of up to 40 characters.")
                    return@setOnClickListener
                }
                if (!WorkAlertFolders.rename(this, folder.id, name)) {
                    input.error = tr("Priečinok sa nepodarilo premenovať.", "Не удалось переименовать папку.", "Could not rename the folder.")
                    return@setOnClickListener
                }
                dialog.dismiss()
                renderGroups(currentGroups)
            }
        }
        dialog.show()
    }

    private fun showMoveFolderDialog(folder: WorkAlertFolder) {
        showFolderPickerDialog(
            tr("Presunúť priečinok „${folder.name}“", "Переместить папку «${folder.name}»", "Move folder “${folder.name}”"),
            folder.id
        ) { destinationId ->
            if (!WorkAlertFolders.moveFolder(this, folder.id, destinationId)) {
                showError(IllegalStateException("Invalid folder destination"))
                return@showFolderPickerDialog
            }
            renderGroups(currentGroups)
        }
    }

    private fun showDeleteFolderDialog(folder: WorkAlertFolder) {
        val contents = WorkAlertFolders.groupsInTree(this, folder.id, currentGroups)
        val hasSubfolders = WorkAlertFolders.children(this, folder.id).isNotEmpty()
        if (contents.isEmpty() && !hasSubfolders) {
            confirm(
                tr("Odstrániť priečinok „${folder.name}“?", "Удалить папку «${folder.name}»?", "Delete folder “${folder.name}”?"),
                tr("Priečinok je prázdny.", "Папка пустая.", "The folder is empty.")
            ) {
                deleteEmptyFolder(folder)
            }
            return
        }
        showDarkChoiceDialog(
            tr("Odstrániť priečinok „${folder.name}“?", "Удалить папку «${folder.name}»?", "Delete folder “${folder.name}”?"),
            arrayOf(
                tr("Odstrániť priečinok aj s obsahom", "Удалить папку вместе с содержимым", "Delete folder with contents"),
                tr("Odstrániť priečinok a presunúť obsah", "Удалить папку, переместив содержимое", "Delete folder and move contents")
            )
        ) { which ->
            if (which == 0) confirmDeleteFolderWithContents(folder, contents)
            else showMoveFolderContentsDialog(folder)
        }
    }

    private fun deleteEmptyFolder(folder: WorkAlertFolder) {
        if (!WorkAlertFolders.deleteTree(this, folder.id)) {
            showError(IllegalStateException("Folder no longer exists"))
            return
        }
        if (activeFolderId == folder.id) activeFolderId = folder.parentId
        renderGroups(currentGroups)
    }

    private fun confirmDeleteFolderWithContents(folder: WorkAlertFolder, groups: List<WorkGroup>) {
        val message = tr(
            "Skupiny, v ktorých ste správcom, sa odstránia pre všetkých členov. Zo skupín, v ktorých ste členom, odídete. Všetky vnorené priečinky sa tiež odstránia.",
            "Группы, где вы администратор, будут удалены у всех участников. Из групп, где вы участник, вы выйдете. Все вложенные папки тоже будут удалены.",
            "Groups you administer will be deleted for all members. You will leave groups where you are a member. All nested folders will also be deleted."
        )
        confirm(
            tr("Odstrániť celý obsah priečinka „${folder.name}“?", "Удалить всё содержимое папки «${folder.name}»?", "Delete all contents of “${folder.name}”?"),
            message
        ) {
            status.text = tr("Odstraňujem obsah priečinka…", "Удаляю содержимое папки…", "Deleting folder contents…")
            fun deleteNext(index: Int) {
                if (index >= groups.size) {
                    val deletedIds = WorkAlertFolders.descendantIds(this, folder.id)
                    if (!WorkAlertFolders.deleteTree(this, folder.id)) {
                        showError(IllegalStateException("Folder no longer exists"))
                        return
                    }
                    if (activeFolderId != null && activeFolderId in deletedIds) activeFolderId = folder.parentId
                    status.text = tr("Priečinok bol odstránený.", "Папка удалена.", "Folder deleted.")
                    refreshGroups()
                    return
                }
                val group = groups[index]
                val done: (Result<Unit>) -> Unit = { result ->
                    runOnUiThread {
                        result.onSuccess {
                            WorkAlertFolders.removeGroup(this, group.groupId)
                            GroupNotifications.cancel(this, group.groupId)
                            deleteNext(index + 1)
                        }.onFailure { showError(it); refreshGroups() }
                    }
                }
                if (group.isAdmin) WorkAlertBackend.deleteGroup(group.groupId, done)
                else WorkAlertBackend.leaveGroup(group.groupId, done)
            }
            deleteNext(0)
        }
    }

    private fun showMoveFolderContentsDialog(folder: WorkAlertFolder) {
        showFolderPickerDialog(
            tr("Presunúť obsah priečinka „${folder.name}“", "Переместить содержимое папки «${folder.name}»", "Move contents of “${folder.name}”"),
            folder.id
        ) { destinationId ->
            if (!WorkAlertFolders.moveContents(this, folder.id, destinationId)) {
                showError(IllegalStateException("Invalid folder destination"))
                return@showFolderPickerDialog
            }
            if (activeFolderId == folder.id) activeFolderId = destinationId
            renderGroups(currentGroups)
        }
    }

    private fun showFolderPickerDialog(title: String, sourceFolderId: String, onDestinationSelected: (String?) -> Unit) {
        var pickerFolderId: String? = null
        val excludedIds = WorkAlertFolders.descendantIds(this, sourceFolderId)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }
        val breadcrumb = label("", 14f, Color.rgb(169, 183, 194), Gravity.CENTER_VERTICAL or Gravity.START).apply {
            isSingleLine = true
            highlightColor = Color.TRANSPARENT
            setPadding(0, dp(4), dp(4), dp(8))
        }
        val breadcrumbScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(breadcrumb, FrameLayout.LayoutParams(-2, -1))
        }
        content.addView(breadcrumbScroll, LinearLayout.LayoutParams(-1, dp(40)))
        val folderRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val folderScroll = ScrollView(this).apply { addView(folderRows) }
        content.addView(folderScroll, LinearLayout.LayoutParams(-1, dp(220)))
        var pickerDialog: AlertDialog? = null
        val moveHereButton = makeButton("", Color.rgb(99, 214, 155)) {
            pickerDialog?.dismiss()
            onDestinationSelected(pickerFolderId)
        }.apply { setTextColor(Color.rgb(16, 35, 26)) }
        content.addView(moveHereButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        val expandedIds = mutableSetOf<String>()
        lateinit var refreshPicker: () -> Unit
        fun addFolderRows(parentId: String?, depth: Int) {
            WorkAlertFolders.children(this, parentId).filterNot { it.id in excludedIds }.forEach { folder ->
                val children = WorkAlertFolders.children(this, folder.id).filterNot { it.id in excludedIds }
                val expanded = folder.id in expandedIds
                val selected = pickerFolderId == folder.id
                val marker = when { children.isEmpty() -> "  "; expanded -> "▾"; else -> "▸" }
                folderRows.addView(makeButton("$marker  📁  ${folder.name}", Color.rgb(36, 52, 66)) {
                    val wasSelected = pickerFolderId == folder.id
                    pickerFolderId = folder.id
                    if (children.isNotEmpty()) {
                        if (wasSelected && expanded) expandedIds.remove(folder.id) else expandedIds.add(folder.id)
                    }
                    refreshPicker()
                }.apply {
                    gravity = Gravity.CENTER_VERTICAL or Gravity.START
                    setPadding(dp(14), dp(6), dp(12), dp(6))
                    setTextColor(if (selected) Color.rgb(99, 214, 155) else Color.rgb(242, 245, 247))
                    background = GradientDrawable().apply {
                        setColor(if (selected) Color.rgb(43, 69, 66) else Color.rgb(36, 52, 66))
                        setStroke(dp(1), if (selected) Color.rgb(99, 214, 155) else Color.rgb(64, 84, 99))
                        cornerRadius = dp(13).toFloat()
                    }
                }, LinearLayout.LayoutParams(-1, dp(52)).apply { marginStart = dp(depth * 18); bottomMargin = dp(8) })
                if (expanded) addFolderRows(folder.id, depth + 1)
            }
        }
        refreshPicker = {
            if (WorkAlertFolders.find(this, pickerFolderId) == null || (pickerFolderId != null && pickerFolderId in excludedIds)) pickerFolderId = null
            breadcrumb.text = folderBreadcrumb(pickerFolderId) { destination ->
                if (destination == null || destination !in excludedIds) pickerFolderId = destination
                WorkAlertFolders.path(this, pickerFolderId).forEach { expandedIds.add(it.id) }
                refreshPicker()
            }
            breadcrumb.movementMethod = android.text.method.LinkMovementMethod.getInstance()
            folderRows.removeAllViews()
            addFolderRows(null, 0)
            if (WorkAlertFolders.all(this).none { it.id !in excludedIds }) {
                folderRows.addView(label(tr("Zatiaľ tu nie sú iné priečinky.", "Других папок пока нет.", "There are no other folders yet."), 13f, Color.rgb(169, 183, 194), Gravity.CENTER).apply {
                    setPadding(dp(8), dp(14), dp(8), dp(14))
                })
            }
            moveHereButton.text = if (pickerFolderId == null) {
                tr("PRESUNÚŤ NA HLAVNÚ OBRAZOVKU", "ПЕРЕМЕСТИТЬ НА ГЛАВНЫЙ ЭКРАН", "MOVE TO MAIN SCREEN")
            } else tr("PRESUNÚŤ SEM", "ПЕРЕМЕСТИТЬ СЮДА", "MOVE HERE")
        }
        pickerDialog = AlertDialog.Builder(this).setTitle(title).setView(content)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null).create()
        pickerDialog?.setOnShowListener {
            pickerDialog?.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51)); setStroke(dp(1), Color.rgb(64, 84, 99)); cornerRadius = dp(16).toFloat()
            })
            refreshPicker()
        }
        pickerDialog?.show()
    }
    private fun showMoveGroupDialog(group: WorkGroup) {
        var pickerFolderId: String? = null
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }
        val breadcrumb = label("", 14f, Color.rgb(169, 183, 194), Gravity.CENTER_VERTICAL or Gravity.START).apply {
            isSingleLine = true
            highlightColor = Color.TRANSPARENT
            setPadding(0, dp(4), dp(4), dp(8))
        }
        val breadcrumbScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(breadcrumb, FrameLayout.LayoutParams(-2, -1))
        }
        content.addView(breadcrumbScroll, LinearLayout.LayoutParams(-1, dp(40)))

        val folderRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val expandedFolderIds = mutableSetOf<String>()
        val folderScroll = ScrollView(this).apply {
            isFillViewport = false
            addView(folderRows)
        }
        content.addView(folderScroll, LinearLayout.LayoutParams(-1, dp(220)))

        var moveDialog: AlertDialog? = null
        val moveHereButton = makeButton("", Color.rgb(99, 214, 155)) {
            WorkAlertFolders.moveGroup(this, group.groupId, pickerFolderId)
            moveDialog?.dismiss()
            renderGroups(currentGroups)
        }.apply { setTextColor(Color.rgb(16, 35, 26)) }
        content.addView(moveHereButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })

        val createFolderButton = makeButton(
            tr("＋ VYTVORIŤ PRIEČINOK TU", "＋ СОЗДАТЬ ПАПКУ ЗДЕСЬ", "＋ CREATE FOLDER HERE"),
            Color.rgb(36, 52, 66)
        ) {
            val parentFolderId = pickerFolderId
            moveDialog?.dismiss()
            showCreateFolderDialog(parentFolderId, group)
        }.apply { textSize = 12f }
        content.addView(createFolderButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) })

        lateinit var refreshPicker: () -> Unit
        fun addFolderRows(parentId: String?, depth: Int) {
            WorkAlertFolders.children(this, parentId).forEach { folder ->
                val children = WorkAlertFolders.children(this, folder.id)
                val isExpanded = folder.id in expandedFolderIds
                val isSelected = pickerFolderId == folder.id
                val marker = when {
                    children.isEmpty() -> "  "
                    isExpanded -> "▾"
                    else -> "▸"
                }
                folderRows.addView(makeButton("$marker  📁  ${folder.name}", Color.rgb(36, 52, 66)) {
                    val wasSelected = pickerFolderId == folder.id
                    pickerFolderId = folder.id
                    if (children.isNotEmpty()) {
                        if (wasSelected && isExpanded) expandedFolderIds.remove(folder.id)
                        else expandedFolderIds.add(folder.id)
                    }
                    refreshPicker()
                }.apply {
                    gravity = Gravity.CENTER_VERTICAL or Gravity.START
                    setPadding(dp(14), dp(6), dp(12), dp(6))
                    setTextColor(if (isSelected) Color.rgb(99, 214, 155) else Color.rgb(242, 245, 247))
                    background = GradientDrawable().apply {
                        setColor(if (isSelected) Color.rgb(43, 69, 66) else Color.rgb(36, 52, 66))
                        setStroke(dp(1), if (isSelected) Color.rgb(99, 214, 155) else Color.rgb(64, 84, 99))
                        cornerRadius = dp(13).toFloat()
                    }
                }, LinearLayout.LayoutParams(-1, dp(52)).apply {
                    marginStart = dp(depth * 18)
                    bottomMargin = dp(8)
                })
                if (isExpanded) addFolderRows(folder.id, depth + 1)
            }
        }

         refreshPicker = {
            if (WorkAlertFolders.find(this, pickerFolderId) == null) pickerFolderId = null
            breadcrumb.text = folderBreadcrumb(pickerFolderId) { destination ->
                pickerFolderId = destination
                WorkAlertFolders.path(this, destination).forEach { expandedFolderIds.add(it.id) }
                refreshPicker()
            }
            breadcrumb.movementMethod = android.text.method.LinkMovementMethod.getInstance()
            folderRows.removeAllViews()
            addFolderRows(null, 0)
            if (WorkAlertFolders.children(this, null).isEmpty()) {
                folderRows.addView(label(
                    tr("Zatiaľ tu nie sú žiadne priečinky.", "Пока нет папок.", "There are no folders yet."),
                    13f,
                    Color.rgb(169, 183, 194),
                    Gravity.CENTER
                ).apply { setPadding(dp(8), dp(14), dp(8), dp(14)) })
            }
            moveHereButton.text = if (pickerFolderId == null) {
                tr("PRESUNÚŤ NA HLAVNÚ OBRAZOVKU", "ПЕРЕМЕСТИТЬ НА ГЛАВНЫЙ ЭКРАН", "MOVE TO MAIN SCREEN")
            } else {
                tr("PRESUNÚŤ SEM", "ПЕРЕМЕСТИТЬ СЮДА", "MOVE HERE")
            }
        }

        moveDialog = AlertDialog.Builder(this)
            .setTitle(tr("Presunúť skupinu „${group.name}“", "Переместить группу «${group.name}»", "Move group \"${group.name}\""))
            .setView(content)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
            .create()
        moveDialog?.setOnShowListener {
            moveDialog?.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51))
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(16).toFloat()
            })
            refreshPicker()
        }
        moveDialog?.show()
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
            styleDarkChoiceList(dialog.listView)
        }
        dialog.show()
    }

    private fun styleDarkChoiceList(listView: ListView) {
        listView.apply {
            setBackgroundColor(Color.rgb(27, 40, 51))
            divider = ColorDrawable(Color.rgb(27, 40, 51))
            dividerHeight = dp(8)
            setPadding(dp(12), dp(12), dp(12), dp(16))
            clipToPadding = false
            setCacheColorHint(Color.TRANSPARENT)
            post {
                for (index in 0 until childCount) {
                    (getChildAt(index) as? TextView)?.apply {
                        setTextColor(Color.rgb(242, 245, 247))
                        textSize = 15f
                        gravity = Gravity.CENTER_VERTICAL
                        minHeight = dp(50)
                        setPadding(dp(16), dp(10), dp(16), dp(10))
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

    private fun handleSignalButtonTap(group: WorkGroup) {
        if (group.cardType == "message") {
            showMessageComposer(group)
            return
        }
        val eventId = GroupNotifications.currentEventId(this, group.groupId)
        val isActive = GroupNotifications.signalStatus(this, group.groupId) in setOf("pending", "yes", "no") && !eventId.isNullOrBlank()
        if (!isActive || eventId == null) {
            pendingSignalTaps.remove(group.groupId)?.let { signalTapHandler.removeCallbacks(it.second) }
            sendGroupSignal(group)
            return
        }
        val pendingTap = pendingSignalTaps[group.groupId]
        if (pendingTap != null && pendingTap.first == eventId) {
            pendingSignalTaps.remove(group.groupId)
            signalTapHandler.removeCallbacks(pendingTap.second)
            status.text = tr("Ruším signál…", "Сбрасываю сигнал…", "Resetting signal…")
            GroupNotifications.clearSignal(this, group.groupId, group.name, eventId) { result ->
                runOnUiThread {
                    result.onSuccess {
                        status.text = tr("Signál bol zrušený.", "Сигнал сброшен.", "Signal reset.")
                        renderGroups(currentGroups)
                    }.onFailure { showError(it) }
                }
            }
            return
        }
        pendingTap?.let { signalTapHandler.removeCallbacks(it.second) }
        lateinit var task: Runnable
        task = Runnable {
            if (pendingSignalTaps[group.groupId]?.second !== task) return@Runnable
            pendingSignalTaps.remove(group.groupId)
            if (GroupNotifications.currentEventId(this, group.groupId) == eventId &&
                GroupNotifications.signalStatus(this, group.groupId) in setOf("pending", "yes", "no")) {
                sendGroupSignal(group)
            }
        }
        pendingSignalTaps[group.groupId] = eventId to task
        signalTapHandler.postDelayed(task, SIGNAL_DOUBLE_TAP_DELAY_MS)
    }

    private fun showMessageComposer(group: WorkGroup) {
        val input = editText(tr("Krátka správa", "Короткое сообщение", "Short message"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        input.filters = arrayOf(android.text.InputFilter.LengthFilter(100))
        val dialog = AlertDialog.Builder(this).setTitle(tr("Správa pre skupinu „${group.name}“", "Сообщение для группы «${group.name}»", "Message for group “${group.name}”"))
            .setView(dialogInputView(input))
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
            .setPositiveButton(tr("ODOSLAŤ", "ОТПРАВИТЬ", "SEND"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val message = input.text.toString().trim()
                if (message.isBlank()) {
                    input.error = tr("Zadajte správu", "Введите сообщение", "Enter a message")
                    return@setOnClickListener
                }
                dialog.dismiss()
                sendGroupSignal(group, message)
            }
        }
        dialog.show()
    }
    private fun sendGroupSignal(group: WorkGroup, message: String? = null) {
        if (!GroupNotifications.isEnabled(this, group.groupId)) {
            GroupNotifications.setEnabled(this, group.groupId, true, group.name)
            renderGroups(currentGroups)
        }
        AlertTone.vibrateOnly(this)
        status.text = if (message == null) tr("Odosielam signál: ${group.name}…", "Отправляю сигнал: ${group.name}…") else tr("Odosielam správu…", "Отправляю сообщение…", "Sending message…")
        WorkAlertBackend.sendGroupSignal(group.groupId, message) { result ->
            runOnUiThread {
                result.onSuccess {
                    status.text = if (message == null) tr("Signál bol odoslaný skupine „${group.name}“.", "Сигнал отправлен группе «${group.name}».") else tr("Správa bola odoslaná skupine „${group.name}“.", "Сообщение отправлено группе «${group.name}».", "Message sent to group “${group.name}”.")
                }.onFailure { showError(it) }
            }
        }
    }
    private fun showCreateGroupDialog() {
        val types = arrayOf(
            tr("Karta signálu", "Карточка сигнала", "Signal card"),
            tr("Karta správy", "Карточка сообщения", "Message card")
        )
        AlertDialog.Builder(this).setTitle(tr("Vyberte typ karty", "Выберите тип карточки", "Choose card type"))
            .setItems(types) { _, selected -> showCreateGroupNameDialog(if (selected == 1) "message" else "signal") }
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
            .show()
    }

    private fun showCreateGroupNameDialog(cardType: String) {
        val destinationFolderId = activeFolderId
        val input = editText(tr("Názov skupiny", "Название группы", "Group name"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (cardType == "message") tr("Nová karta správy", "Новая карточка сообщения", "New message card") else tr("Nová karta signálu", "Новая карточка сигнала", "New signal card"))
            .setView(dialogInputView(input))
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА", "CANCEL"), null)
            .setPositiveButton(tr("VYTVORIŤ", "СОЗДАТЬ", "CREATE"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isBlank() || name.length > 40) {
                    input.error = tr("Zadajte názov s dĺžkou najviac 40 znakov", "Введите название до 40 символов", "Enter a name up to 40 characters")
                    return@setOnClickListener
                }
                dialog.dismiss()
                status.text = tr("Vytváram skupinu…", "Создаю группу…", "Creating group…")
                WorkAlertBackend.createGroup(name, cardType) { result ->
                    runOnUiThread {
                        result.onSuccess { (group, code) ->
                            WorkAlertFolders.moveGroup(this, group.groupId, destinationFolderId)
                            val typeLabel = if (cardType == "message") tr("Karta správy", "Карточка сообщения", "Message card") else tr("Karta signálu", "Карточка сигнала", "Signal card")
                            AlertDialog.Builder(this).setTitle(tr("Skupina bola vytvorená", "Группа создана", "Group created"))
                                .setMessage(tr("$typeLabel: ${group.name}\nPozývací kód: $code\n\nKód môžeš používať opakovane, kým ho správca nezmení.", "$typeLabel: ${group.name}\nКод приглашения: $code\n\nСохрани код. Его можно использовать повторно, пока администратор его не изменит.", "$typeLabel: ${group.name}\nJoin code: $code\n\nSave this code. It can be reused until the administrator changes it."))
                                .setPositiveButton("OK") { _, _ -> refreshGroups() }.show()
                        }.onFailure { showError(it) }
                    }
                }
            }
        }
        dialog.show()
    }
    private fun showJoinDialog() {
        val input = editText(tr("4 číslice", "4 цифры"), InputType.TYPE_CLASS_NUMBER)
        AlertDialog.Builder(this).setTitle(tr("Vstúpiť do skupiny", "Вступить в группу")).setView(dialogInputView(input))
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
                    AlertDialog.Builder(this).setTitle(tr("Nový názov", "Новое название")).setView(dialogInputView(input))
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
            styleDarkChoiceList(dialog.listView)
            WorkAlertBackend.getGroupCode(group.groupId) { result ->
                runOnUiThread {
                    result.onSuccess { code -> codeLabel.text = tr("KÓD: $code", "КОД: $code") }
                        .onFailure { codeLabel.text = tr("KÓD: —", "КОД: —") }
                }
            }
        }
        dialog.show()
    }
    private fun dialogInputView(input: EditText) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(10), dp(18), dp(8))
        addView(input, LinearLayout.LayoutParams(-1, -2))
    }

    private fun confirm(title: String, message: String, action: () -> Unit) {
        val dialog = AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton(tr("ZRUŠIŤ", "ОТМЕНА"), null)
            .setPositiveButton(tr("POTVRDIŤ", "ПОДТВЕРДИТЬ")) { _, _ -> action() }
            .create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.rgb(27, 40, 51))
                setStroke(dp(1), Color.rgb(64, 84, 99))
                cornerRadius = dp(16).toFloat()
            })
            dialog.findViewById<TextView>(android.R.id.message)?.apply {
                setTextColor(Color.rgb(242, 245, 247))
                setPadding(dp(20), dp(10), dp(20), dp(16))
            }
        }
        dialog.show()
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
        private const val SIGNAL_DOUBLE_TAP_DELAY_MS = 450L
        private const val REQUEST_NOTIFICATIONS = 1001
        private const val KEY_ACTIVE_FOLDER = "active_folder_id"
        private const val PREFS_NOTIFICATION_SELECTION = "workalert_notification_selection"
        private const val KEY_NOTIFICATION_SELECTION = "group_states"
        private const val KEY_HAS_NOTIFICATION_SELECTION = "has_group_states"
        private const val PREFS_ALARM_VOLUME = "workalert_alarm_volume"
        private const val KEY_ALARM_VOLUME_ACTIVE = "alarm_volume_active"
        private const val KEY_ALARM_VOLUME_ORIGINAL = "alarm_volume_original"
    }
}













