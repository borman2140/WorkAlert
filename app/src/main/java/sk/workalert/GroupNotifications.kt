package sk.workalert

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews

/** One independent, persistent notification per WorkAlert group. */
object GroupNotifications {
    private const val CHANNEL_ID = "workalert_groups"
    const val ACTION_GROUP_SIGNAL = "sk.workalert.ACTION_GROUP_SIGNAL"
    const val ACTION_GROUP_DISMISS = "sk.workalert.ACTION_GROUP_DISMISS"
    const val EXTRA_GROUP_ID = "group_id"
    const val EXTRA_GROUP_NAME = "group_name"
    private const val ID_BASE = 20000
    private const val ID_RANGE = 900000
    private const val PREFS = "workalert_group_notifications"
    private const val KEY_GROUP_IDS = "group_ids"
    private const val KEY_ID_PREFIX = "notification_id_"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = manager(context)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WorkAlert — уведомления групп",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Отдельное уведомление и кнопка сигнала для каждой группы"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun show(context: Context, group: WorkGroup) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        createChannel(context)
        val notificationId = notificationId(context, group.groupId)
        val requestCode = notificationId

        val signalIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = ACTION_GROUP_SIGNAL
            data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}/signal")
            putExtra(EXTRA_GROUP_ID, group.groupId)
            putExtra(EXTRA_GROUP_NAME, group.name)
        }
        val signalPendingIntent = PendingIntent.getBroadcast(
            context, requestCode, signalIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = ACTION_GROUP_DISMISS
            data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}/dismiss")
            putExtra(EXTRA_GROUP_ID, group.groupId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context, requestCode + ID_RANGE, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("workalert://group/${Uri.encode(group.groupId)}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context, requestCode + (ID_RANGE * 2), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Reuse the exact RemoteViews layout from stable WorkAlert 1.0.
        val compactView = RemoteViews(context.packageName, R.layout.notification_workalert).apply {
            setTextViewText(R.id.action_signal, group.name.uppercase())
            setOnClickPendingIntent(R.id.action_stop, dismissPendingIntent)
            setOnClickPendingIntent(R.id.action_signal, signalPendingIntent)
        }
        val expandedView = RemoteViews(context.packageName, R.layout.notification_workalert_expanded).apply {
            setTextViewText(R.id.action_signal, group.name.uppercase())
            setOnClickPendingIntent(R.id.action_stop, dismissPendingIntent)
            setOnClickPendingIntent(R.id.action_signal, signalPendingIntent)
        }

        val largeIcon = BitmapFactory.decodeResource(
            context.resources, R.drawable.workalert_notification_bell_full
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.workalert_notification_small)
            .setLargeIcon(largeIcon)
            .setColor(Color.rgb(220, 24, 36))
            .setContentTitle("WorkAlert — ${group.name}")
            .setContentText("Сигнал для группы «${group.name}»")
            .setCustomContentView(compactView)
            .setCustomBigContentView(expandedView)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openPendingIntent)
            .build()

        // Deliberately do not assign an Android notification group/group-summary:
        // every group remains an independent notification in the shade.
        manager(context).notify(notificationId, notification)
        remember(context, group.groupId)
    }

    fun sync(context: Context, groups: List<WorkGroup>) {
        val prefs = preferences(context)
        val old = prefs.getStringSet(KEY_GROUP_IDS, emptySet())?.toSet() ?: emptySet()
        val current = groups.map { it.groupId }.toSet()
        (old - current).forEach { cancel(context, it) }
        groups.forEach { show(context, it) }
        preferences(context).edit().putStringSet(KEY_GROUP_IDS, current).apply()
    }

    fun cancel(context: Context, groupId: String) {
        val prefs = preferences(context)
        val id = prefs.getInt(KEY_ID_PREFIX + groupId, stableFallbackId(groupId))
        manager(context).cancel(id)
        val groups = prefs.getStringSet(KEY_GROUP_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        groups.remove(groupId)
        prefs.edit().putStringSet(KEY_GROUP_IDS, groups).remove(KEY_ID_PREFIX + groupId).apply()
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
