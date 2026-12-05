package sk.workalert

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews

/** One independent, persistent notification per WorkAlert group. */
object GroupNotifications {
    private const val CHANNEL_ID = "workalert_groups"
    const val ACTION_GROUP_SIGNAL = "sk.workalert.ACTION_GROUP_SIGNAL"
    const val ACTION_GROUP_ANSWER = "sk.workalert.ACTION_GROUP_ANSWER"
    const val ACTION_GROUP_RESET = "sk.workalert.ACTION_GROUP_RESET"
    const val ACTION_GROUP_MESSAGE_REPLY = "sk.workalert.ACTION_GROUP_MESSAGE_REPLY"
    const val ACTION_STATE_CHANGED = "sk.workalert.ACTION_GROUP_STATE_CHANGED"
    const val EXTRA_GROUP_ID = "group_id"
    const val EXTRA_GROUP_NAME = "group_name"
    const val EXTRA_CARD_TYPE = "card_type"
    const val EXTRA_EVENT_ID = "event_id"
    const val EXTRA_ANSWER = "answer"
    const val EXTRA_REMOTE_REPLY_TEXT = "message_reply_text"
    const val EXTRA_PREVIEW_MESSAGE = "preview_message"
    const val EXTRA_PREVIEW_GROUP_NAME = "preview_group_name"
    private const val ID_BASE = 20000
    private const val ID_RANGE = 900000
    private const val PREFS = "workalert_group_notifications"
    private const val KEY_GROUP_IDS = "group_ids"
    private const val KEY_ID_PREFIX = "notification_id_"
    private const val KEY_EVENT_PREFIX = "event_id_"
    private const val KEY_STATUS_PREFIX = "signal_status_"
    private const val KEY_REVISION_PREFIX = "signal_revision_"
    private const val KEY_SOUND_PREFIX = "signal_sound_"
    private const val KEY_MESSAGE_PREFIX = "signal_message_"
    private const val KEY_CARD_TYPE_PREFIX = "card_type_"
    private const val KEY_ENABLED_PREFIX = "notification_enabled_"
    private val IDLE_BUTTON_COLOR = Color.rgb(36, 52, 66)
    private val NO_BUTTON_COLOR = Color.rgb(116, 63, 67)
    private val YES_BUTTON_COLOR = Color.rgb(99, 214, 155)

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = manager(context)
            val channel = NotificationChannel(
                CHANNEL_ID,
                WorkAlertLanguage.text(context, "WorkAlert — skupinové upozornenia", "WorkAlert — уведомления групп"),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = WorkAlertLanguage.text(context, "Samostatné upozornenie a tlačidlo signálu pre každú skupinu", "Отдельное уведомление и кнопка сигнала для каждой группы")
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun show(context: Context, group: WorkGroup) {
        if (!isEnabled(context, group.groupId)) return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        createChannel(context)
        val notificationId = notificationId(context, group.groupId)
        val requestCode = notificationId
        val signalState = preferences(context)
        val eventId = signalState.getString(KEY_EVENT_PREFIX + group.groupId, null)
        val signalStatus = signalState.getString(KEY_STATUS_PREFIX + group.groupId, "idle") ?: "idle"
        val isPending = signalStatus == "pending" && !eventId.isNullOrBlank()
        val hasActiveSignal = signalStatus in setOf("pending", "yes", "no") && !eventId.isNullOrBlank()
        val signalMessage = if (group.cardType == "message" && hasActiveSignal) {
            signalState.getString(KEY_MESSAGE_PREFIX + group.groupId, null)?.takeIf { it.isNotBlank() }
        } else null

        val signalPendingIntent: PendingIntent? = if (group.cardType == "message") null else {
            val signalIntent = Intent(context, AlertActionReceiver::class.java).apply {
                action = ACTION_GROUP_SIGNAL
                data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}/signal")
                putExtra(EXTRA_GROUP_ID, group.groupId)
                putExtra(EXTRA_GROUP_NAME, group.name)
                putExtra(EXTRA_CARD_TYPE, group.cardType)
            }
            PendingIntent.getBroadcast(
                context, requestCode, signalIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val resetPendingIntent: PendingIntent? = if (group.cardType != "message") null else {
            val resetIntent = Intent(context, AlertActionReceiver::class.java).apply {
                action = ACTION_GROUP_RESET
                data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}/reset-message")
                putExtra(EXTRA_GROUP_ID, group.groupId)
                putExtra(EXTRA_GROUP_NAME, group.name)
                putExtra(EXTRA_EVENT_ID, eventId)
            }
            PendingIntent.getBroadcast(
                context, requestCode + ID_RANGE * 5, resetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val replyPendingIntent: PendingIntent? = if (group.cardType != "message") null else {
            val replyIntent = Intent(context, AlertActionReceiver::class.java).apply {
                action = ACTION_GROUP_MESSAGE_REPLY
                data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}/reply")
                putExtra(EXTRA_GROUP_ID, group.groupId)
                putExtra(EXTRA_GROUP_NAME, group.name)
            }
            var replyFlags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) replyFlags = replyFlags or PendingIntent.FLAG_MUTABLE
            PendingIntent.getBroadcast(context, requestCode + ID_RANGE * 6, replyIntent, replyFlags)
        }
        fun answerPendingIntent(answer: String): PendingIntent {
            val answerIntent = Intent(context, AlertActionReceiver::class.java).apply {
                action = ACTION_GROUP_ANSWER
                data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}/$answer")
                putExtra(EXTRA_GROUP_ID, group.groupId)
                putExtra(EXTRA_GROUP_NAME, group.name)
                putExtra(EXTRA_EVENT_ID, eventId)
                putExtra(EXTRA_ANSWER, answer)
            }
            val offset = if (answer == "yes") ID_RANGE * 3 else ID_RANGE * 4
            return PendingIntent.getBroadcast(
                context, requestCode + offset, answerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val signalColor = if (hasActiveSignal) Color.rgb(227, 180, 78) else Color.rgb(183, 65, 75)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context, requestCode + (ID_RANGE * 2), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun configureButtons(view: RemoteViews) {
            val isMessageCard = group.cardType == "message"
            val hasMessageText = isMessageCard && !signalMessage.isNullOrBlank()
            view.setTextViewText(R.id.action_group_name, group.name)
            view.setViewVisibility(R.id.action_group_name, if (hasMessageText) android.view.View.VISIBLE else android.view.View.GONE)
            view.setTextViewText(R.id.action_signal_text, signalMessage ?: group.name.uppercase())
            view.setTextViewText(
                R.id.action_no,
                if (isMessageCard) WorkAlertLanguage.text(context, "ZRUŠIŤ", "СБРОС", "RESET")
                else WorkAlertLanguage.text(context, "NIE", "НЕТ", "NO")
            )
            view.setTextViewText(R.id.action_yes, WorkAlertLanguage.text(context, "ÁNO", "ДА", "YES"))
            view.setInt(R.id.action_signal, "setBackgroundColor", signalColor)
            val noColor = if (isMessageCard) NO_BUTTON_COLOR else if (signalStatus == "no") NO_BUTTON_COLOR else IDLE_BUTTON_COLOR
            val yesColor = if (signalStatus == "yes") YES_BUTTON_COLOR else IDLE_BUTTON_COLOR
            view.setInt(R.id.action_no, "setBackgroundColor", noColor)
            view.setInt(R.id.action_yes, "setBackgroundColor", yesColor)
            view.setTextColor(R.id.action_signal_text, if (hasActiveSignal) Color.rgb(16, 35, 26) else Color.rgb(242, 245, 247))
            view.setTextColor(R.id.action_no, if (isMessageCard || signalStatus == "no") Color.rgb(242, 245, 247) else Color.rgb(169, 183, 194))
            view.setTextColor(R.id.action_yes, if (signalStatus == "yes") Color.rgb(16, 35, 26) else Color.rgb(169, 183, 194))
            view.setTextViewTextSize(R.id.action_no, android.util.TypedValue.COMPLEX_UNIT_SP, if (isMessageCard) 9f else 12f)
            if (isMessageCard) {
                resetPendingIntent?.let { view.setOnClickPendingIntent(R.id.action_no, it) }
                view.setViewVisibility(R.id.action_yes, android.view.View.GONE)
            } else {
                view.setViewVisibility(R.id.action_yes, android.view.View.VISIBLE)
                signalPendingIntent?.let { view.setOnClickPendingIntent(R.id.action_signal, it) }
                view.setOnClickPendingIntent(R.id.action_no, answerPendingIntent("no"))
                view.setOnClickPendingIntent(R.id.action_yes, answerPendingIntent("yes"))
            }
        }

        val compactView = RemoteViews(context.packageName, R.layout.notification_group_workalert).apply {
            configureButtons(this)
        }
        val expandedView = RemoteViews(context.packageName, R.layout.notification_group_workalert_expanded).apply {
            configureButtons(this)
            setTextViewText(R.id.expanded_group_name, group.name)
            setTextViewText(R.id.expanded_message, signalMessage.orEmpty())
            val messageVisibility = if (needsExpandedMessageBlock(context, signalMessage)) android.view.View.VISIBLE else android.view.View.GONE
            setViewVisibility(R.id.expanded_group_name, messageVisibility)
            setViewVisibility(R.id.expanded_message, messageVisibility)
        }
        val largeIcon = BitmapFactory.decodeResource(
            context.resources, R.drawable.workalert_notification_bell_full
        )
        val notificationBuilder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.workalert_notification_small)
            .setLargeIcon(largeIcon)
            .setColor(Color.rgb(99, 214, 155))
            .setContentTitle("WorkAlert — ${group.name}")
            .setContentText(when (signalStatus) {
                "pending" -> WorkAlertLanguage.text(context, "Čaká sa na odpoveď · skupina „${group.name}“", "Коллега ждёт ответа · группа «${group.name}»")
                "yes" -> WorkAlertLanguage.text(context, "Odpoveď: áno · skupina „${group.name}“", "Ответ: да · группа «${group.name}»")
                "no" -> WorkAlertLanguage.text(context, "Odpoveď: nie · skupina „${group.name}“", "Ответ: нет · группа «${group.name}»")
                else -> WorkAlertLanguage.text(context, "Signál pre skupinu „${group.name}“", "Сигнал для группы «${group.name}»")
            })
            .setCustomContentView(compactView)
            .setCustomBigContentView(expandedView)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(if (group.cardType == "message") null else openPendingIntent)

        if (group.cardType == "message") {
            val remoteInput = RemoteInput.Builder(EXTRA_REMOTE_REPLY_TEXT)
                .setLabel(WorkAlertLanguage.text(context, "Krátka správa", "Короткое сообщение", "Short reply"))
                .setAllowFreeFormInput(true)
                .build()
            val replyLabel = WorkAlertLanguage.text(context, "ODPOVEDAŤ", "ОТВЕТИТЬ", "REPLY")
            replyPendingIntent?.let { pendingIntent ->
                val replyIcon = android.graphics.drawable.Icon.createWithResource(context, R.drawable.workalert_notification_small)
                notificationBuilder.addAction(
                    Notification.Action.Builder(replyIcon, replyLabel, pendingIntent)
                        .addRemoteInput(remoteInput)
                        .setAllowGeneratedReplies(false)
                        .build()
                )
            }
        }
        val notification = notificationBuilder.build()

        // Keep each group's notification independent in the shade.
        manager(context).notify(notificationId, notification)
        remember(context, group.groupId)
    }

    private fun needsExpandedMessageBlock(context: Context, message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        // Approximate the center button's inner width after the side controls, notification
        // insets, button margins and button padding have been subtracted.
        val availableWidthDp = (metrics.widthPixels / density) - 24f - 112f - 12f - 12f - 24f
        val availableWidthPx = (availableWidthDp.coerceAtLeast(96f) * density).toInt()
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f * metrics.scaledDensity
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val layout = StaticLayout.Builder.obtain(message, 0, message.length, paint, availableWidthPx)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .build()
        return layout.lineCount >= 4
    }

    fun sync(context: Context, groups: List<WorkGroup>) {
        val prefs = preferences(context)
        val old = prefs.getStringSet(KEY_GROUP_IDS, emptySet())?.toSet() ?: emptySet()
        val current = groups.map { it.groupId }.toSet()
        (old - current).forEach { cancel(context, it) }
        groups.forEach { storeSignalSound(context, it.groupId, it.signalSound); signalStateType(context, it.groupId, it.cardType); show(context, it) }
        preferences(context).edit().putStringSet(KEY_GROUP_IDS, current).apply()
    }

    fun updateSignal(context: Context, groupId: String, groupName: String, eventId: String, status: String, revision: Long, soundId: String? = null, messageText: String? = null) {
        if (groupId.isBlank() || eventId.isBlank() || status !in setOf("pending", "yes", "no", "idle")) return
        val prefs = preferences(context)
        val oldEvent = prefs.getString(KEY_EVENT_PREFIX + groupId, null)
        val oldRevision = prefs.getLong(KEY_REVISION_PREFIX + groupId, -1L)
        if (oldEvent == eventId && revision < oldRevision) return
        val edit = prefs.edit()
        if (!soundId.isNullOrBlank() && AlertTone.isKnownSoundId(soundId)) edit.putString(KEY_SOUND_PREFIX + groupId, soundId)
        edit.putString(KEY_EVENT_PREFIX + groupId, eventId)
            .putString(KEY_STATUS_PREFIX + groupId, status)
            .putLong(KEY_REVISION_PREFIX + groupId, revision)
        if (status == "idle") edit.remove(KEY_MESSAGE_PREFIX + groupId)
        else if (messageText != null) edit.putString(KEY_MESSAGE_PREFIX + groupId, messageText)
        edit.apply()
        context.sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(context.packageName))
        show(context, WorkGroup(groupId, groupName.ifBlank { "WorkAlert" }, false, signalSound(context, groupId), signalStateType(context, groupId)))
    }
    fun signalSound(context: Context, groupId: String): String =
        preferences(context).getString(KEY_SOUND_PREFIX + groupId, "custom_3841") ?: "custom_3841"

    fun setSignalSound(context: Context, groupId: String, soundId: String) {
        if (!AlertTone.isKnownSoundId(soundId)) return
        storeSignalSound(context, groupId, soundId)
        context.sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(context.packageName))
    }

    private fun signalStateType(context: Context, groupId: String, value: String? = null): String {
        val prefs = preferences(context)
        if (value == "signal" || value == "message") prefs.edit().putString(KEY_CARD_TYPE_PREFIX + groupId, value).apply()
        return prefs.getString(KEY_CARD_TYPE_PREFIX + groupId, "signal") ?: "signal"
    }

    private fun storeSignalSound(context: Context, groupId: String, soundId: String) {
        if (!AlertTone.isKnownSoundId(soundId)) return
        preferences(context).edit().putString(KEY_SOUND_PREFIX + groupId, soundId).apply()
    }

    fun signalStatus(context: Context, groupId: String): String =
        preferences(context).getString(KEY_STATUS_PREFIX + groupId, "idle") ?: "idle"

    fun currentEventId(context: Context, groupId: String): String? =
        preferences(context).getString(KEY_EVENT_PREFIX + groupId, null)

    fun currentMessage(context: Context, groupId: String): String? = preferences(context).getString(KEY_MESSAGE_PREFIX + groupId, null)

    fun canAnswer(context: Context, groupId: String, eventId: String): Boolean {
        val prefs = preferences(context)
        return prefs.getString(KEY_EVENT_PREFIX + groupId, null) == eventId &&
            prefs.getString(KEY_STATUS_PREFIX + groupId, "idle") in setOf("pending", "yes", "no")
    }

    fun answerSignal(
        context: Context,
        groupId: String,
        groupName: String,
        eventId: String,
        answer: String,
        done: (Result<Unit>) -> Unit
    ) {
        if (answer !in setOf("yes", "no") || !canAnswer(context, groupId, eventId)) {
            done(Result.failure(IllegalStateException("This signal is no longer active.")))
            return
        }
        val prefs = preferences(context)
        val isAcknowledgement = signalStatus(context, groupId) == answer
        val nextStatus = if (isAcknowledgement) "idle" else answer
        val backendAnswer = if (isAcknowledgement) "clear" else answer
        AlertTone.vibrateOnly(context)
        WorkAlertBackend.answerGroupSignal(groupId, eventId, backendAnswer) { result ->
            result.onSuccess {
                updateSignal(
                    context, groupId, groupName, eventId, nextStatus,
                    prefs.getLong(KEY_REVISION_PREFIX + groupId, 0L) + 1L
                )
            }
            done(result)
        }
    }

    fun clearSignal(
        context: Context,
        groupId: String,
        groupName: String,
        eventId: String,
        done: (Result<Unit>) -> Unit
    ) {
        if (!canAnswer(context, groupId, eventId)) {
            done(Result.failure(IllegalStateException("This signal is no longer active.")))
            return
        }
        val prefs = preferences(context)
        WorkAlertBackend.answerGroupSignal(groupId, eventId, "clear") { result ->
            result.onSuccess {
                updateSignal(
                    context, groupId, groupName, eventId, "idle",
                    prefs.getLong(KEY_REVISION_PREFIX + groupId, 0L) + 1L
                )
            }
            done(result)
        }
    }

    fun dismissAll(context: Context) {
        val groupIds = preferences(context).getStringSet(KEY_GROUP_IDS, emptySet())?.toList() ?: emptyList()
        groupIds.forEach { dismiss(context, it) }
    }

    fun disableAll(context: Context, groups: List<WorkGroup>) {
        val groupIds = (preferences(context).getStringSet(KEY_GROUP_IDS, emptySet())?.toSet() ?: emptySet()) + groups.map { it.groupId }
        groupIds.forEach { setEnabled(context, it, false) }
    }

    fun enableAll(context: Context, groups: List<WorkGroup>) {
        groups.forEach { setEnabled(context, it.groupId, true, it.name) }
    }

    fun setEnabledForGroups(context: Context, groups: List<WorkGroup>, enabled: Boolean) {
        groups.forEach { setEnabled(context, it.groupId, enabled, it.name) }
    }

    fun isEnabled(context: Context, groupId: String): Boolean =
        preferences(context).getBoolean(KEY_ENABLED_PREFIX + groupId, true)

    fun setEnabled(context: Context, groupId: String, enabled: Boolean, groupName: String = "WorkAlert") {
        val prefs = preferences(context)
        prefs.edit().putBoolean(KEY_ENABLED_PREFIX + groupId, enabled).apply()
        if (enabled) {
            remember(context, groupId)
            show(context, WorkGroup(groupId, groupName.ifBlank { "WorkAlert" }, false, signalSound(context, groupId), signalStateType(context, groupId)))
        } else {
            val id = prefs.getInt(KEY_ID_PREFIX + groupId, stableFallbackId(groupId))
            manager(context).cancel(id)
        }
        context.sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(context.packageName))
    }

    fun cancel(context: Context, groupId: String) {
        val prefs = preferences(context)
        val id = prefs.getInt(KEY_ID_PREFIX + groupId, stableFallbackId(groupId))
        manager(context).cancel(id)
        val groups = prefs.getStringSet(KEY_GROUP_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        groups.remove(groupId)
        prefs.edit().putStringSet(KEY_GROUP_IDS, groups)
            .remove(KEY_ID_PREFIX + groupId)
            .remove(KEY_ENABLED_PREFIX + groupId)
            .remove(KEY_MESSAGE_PREFIX + groupId)
            .remove(KEY_CARD_TYPE_PREFIX + groupId)
            .apply()
    }

    /** Disable this group's notification and all future alerts on this phone until enabled again. */
    fun dismiss(context: Context, groupId: String) {
        setEnabled(context, groupId, false)
    }

    private fun notificationId(context: Context, groupId: String): Int {
        val prefs = preferences(context)
        val key = KEY_ID_PREFIX + groupId
        val existing = prefs.getInt(key, -1)
        if (existing >= ID_BASE) return existing

        val used = prefs.all.filterKeys { it.startsWith(KEY_ID_PREFIX) }
            .values.filterIsInstance<Int>().toMutableSet()
        var candidate = stableFallbackId(groupId)
        while (candidate in used) {
            candidate = ID_BASE + ((candidate - ID_BASE + 1) % ID_RANGE)
        }
        prefs.edit().putInt(key, candidate).apply()
        return candidate
    }

    private fun stableFallbackId(groupId: String): Int =
        ID_BASE + ((groupId.hashCode() and 0x7fffffff) % ID_RANGE)

    private fun remember(context: Context, groupId: String) {
        val prefs = preferences(context)
        val ids = prefs.getStringSet(KEY_GROUP_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        ids.add(groupId)
        prefs.edit().putStringSet(KEY_GROUP_IDS, ids).apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
}




