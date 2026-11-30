package sk.workalert

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build

object GroupNotifications {
    private const val CHANNEL_ID = "workalert_groups"
    const val ACTION_GROUP_SIGNAL = "sk.workalert.ACTION_GROUP_SIGNAL"
    const val EXTRA_GROUP_ID = "group_id"
    const val EXTRA_GROUP_NAME = "group_name"
    private const val ID_BASE = 20000

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID, "WorkAlert — групповые сигналы", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Отдельные кнопки отправки сигнала для каждой группы"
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
        val stable = group.groupId.hashCode() and 0x7fffffff
        val notificationId = ID_BASE + (stable % 100000000)
        val requestCode = stable

        val actionIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = ACTION_GROUP_SIGNAL
            putExtra(EXTRA_GROUP_ID, group.groupId)
            putExtra(EXTRA_GROUP_NAME, group.name)
        }
        val actionPendingIntent = PendingIntent.getBroadcast(
            context, requestCode, actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = PendingIntent.getActivity(
            context, requestCode + 1,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.workalert_notification_small)
            .setColor(Color.rgb(220, 24, 36))
            .setContentTitle("WorkAlert — ${group.name}")
            .setContentText("Нажми, чтобы отправить сигнал этой группе")
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.workalert_notification_small),
                    "SIGNÁL — ${group.name.uppercase()}",
                    actionPendingIntent
                ).build()
            )
            .build()

        manager(context).notify(notificationId, notification)
        remember(context, group.groupId, notificationId)
    }

    fun sync(context: Context, groups: List<WorkGroup>) {
        val prefs = context.getSharedPreferences("workalert_group_notifications", Context.MODE_PRIVATE)
        val old = prefs.getStringSet("group_ids", emptySet())?.toSet() ?: emptySet()
        val current = groups.map { it.groupId }.toSet()
        (old - current).forEach { cancel(context, it) }
        groups.forEach { show(context, it) }
        prefs.edit().putStringSet("group_ids", current).apply()
    }

    fun cancel(context: Context, groupId: String) {
        val id = ID_BASE + ((groupId.hashCode() and 0x7fffffff) % 100000000)
        manager(context).cancel(id)
        val prefs = context.getSharedPreferences("workalert_group_notifications", Context.MODE_PRIVATE)
        val ids = prefs.getStringSet("group_ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        ids.remove(groupId)
        prefs.edit().putStringSet("group_ids", ids).apply()
    }

    private fun remember(context: Context, groupId: String, notificationId: Int) {
        val prefs = context.getSharedPreferences("workalert_group_notifications", Context.MODE_PRIVATE)
        val ids = prefs.getStringSet("group_ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        ids.add(groupId)
        prefs.edit().putStringSet("group_ids", ids).apply()
    }

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
}
