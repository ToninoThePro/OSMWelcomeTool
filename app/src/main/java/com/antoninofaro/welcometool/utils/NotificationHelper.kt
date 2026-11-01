package com.antoninofaro.welcometool.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.antoninofaro.welcometool.MainActivity
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.OsmChangeset
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class NotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    companion object {
        const val CHANNEL_ID = "osm_updates_channel"
        const val SILENT_CHANNEL_ID = "osm_updates_channel_silent"
        const val NOTIFICATION_ID = 1001
        const val NEW_MAPPER_CHANNEL = "NEW_MAPPER_CHANNEL"
        const val SILENT_NEW_MAPPER_CHANNEL = "NEW_MAPPER_CHANNEL_SILENT"
        const val NEW_USER_NOTIFICATION_ID = 2001
        const val FIRST_SIGHTING_NOTIFICATION_ID = 2002

        private const val QUIET_HOURS_START = 22
        private const val QUIET_HOURS_END = 7
    }

    private fun NotificationCompat.Builder.setTimeoutSafe(timeoutMs: Long) {
        if (Build.VERSION.SDK_INT >= 26) {
            setTimeoutAfter(timeoutMs)
        }
    }

    private fun isQuietNow(quietHoursEnabled: Boolean): Boolean {
        if (!quietHoursEnabled) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= QUIET_HOURS_START || hour < QUIET_HOURS_END
    }

    fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Quiet hours need dedicated channels: the sound of an existing channel cannot be
            // changed after creation, and per-notification sound is ignored on Android 8+.
            createChannel(
                CHANNEL_ID,
                R.string.channel_updates_name,
                R.string.channel_updates_desc
            )
            createChannel(
                SILENT_CHANNEL_ID,
                R.string.channel_updates_silent_name,
                R.string.channel_updates_desc,
                silent = true
            )
            createChannel(
                NEW_MAPPER_CHANNEL,
                R.string.channel_new_mapper_name,
                R.string.channel_new_mapper_desc
            )
            createChannel(
                SILENT_NEW_MAPPER_CHANNEL,
                R.string.channel_new_mapper_silent_name,
                R.string.channel_new_mapper_desc,
                silent = true
            )
        }
    }

    private fun createChannel(
        id: String,
        @StringRes nameRes: Int,
        @StringRes descRes: Int,
        silent: Boolean = false
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val importance = if (silent) {
            NotificationManager.IMPORTANCE_LOW
        } else {
            NotificationManager.IMPORTANCE_DEFAULT
        }
        val channel = NotificationChannel(id, context.getString(nameRes), importance).apply {
            description = context.getString(descRes)
            if (silent) {
                setSound(null, null)
                enableVibration(false)
            }
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun sendTestNotification() {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.notif_test_title))
            .setContentText(context.getString(R.string.notif_test_body))
            .setAutoCancel(true)

        try {
            if (Build.VERSION.SDK_INT >= 33) {
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    Timber.w("Missing POST_NOTIFICATIONS permission for test notification")
                    return
                }
            }

            with(NotificationManagerCompat.from(context)) {
                notify(999, builder.build())
            }
        } catch (e: SecurityException) {
            Timber.e(e, "SecurityException while showing test notification")
        }
    }

    fun sendNewChangesetsNotification(
        newChangesets: List<OsmChangeset>,
        individual: Boolean = false,
        autoDismissHours: Int = 0,
        quietHours: Boolean = false
    ) {
        val channelId = if (isQuietNow(quietHours)) SILENT_CHANNEL_ID else CHANNEL_ID
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    Timber.w("Missing POST_NOTIFICATIONS permission. Notification not sent.")
                    return
                }
            }

            val notificationManager = NotificationManagerCompat.from(context)

            if (individual) {
                newChangesets.take(10).forEach { cs ->
                    val intent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        putExtra("DEEP_LINK_CHANGESET_ID", cs.id.toString())
                    }
                    val pendingIntent: PendingIntent = PendingIntent.getActivity(
                        context,
                        cs.id.toInt(),
                        intent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )

                    val comment = cs.tags?.get("comment")
                        ?: context.getString(R.string.no_comment_placeholder)

                    val builder = NotificationCompat.Builder(context, channelId)
                        .setSmallIcon(android.R.drawable.ic_dialog_map)
                        .setContentTitle(
                            context.getString(
                                R.string.notif_individual_changeset_title,
                                cs.id
                            )
                        )
                        .setContentText(
                            context.getString(
                                R.string.notif_individual_changeset_text,
                                cs.user,
                                comment
                            )
                        )
                        .setContentIntent(pendingIntent)
                        .setAutoCancel(true)

                    if (autoDismissHours > 0) {
                        builder.setTimeoutSafe(autoDismissHours * 60 * 60 * 1000L)
                    }

                    notificationManager.notify(10000 + (cs.id % 10000).toInt(), builder.build())
                }
            } else {
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    putExtra("DEEP_LINK_CHANGESETS_TAB", true)
                }
                val pendingIntent: PendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                val count = newChangesets.size
                val distinctUsers = newChangesets.mapTo(mutableSetOf()) { it.user }
                val bodyText = if (distinctUsers.size <= 3) {
                    context.getString(
                        R.string.notif_changeset_list,
                        count,
                        distinctUsers.joinToString(", ")
                    )
                } else {
                    context.getString(R.string.notif_changeset_count, count, distinctUsers.size)
                }

                val inboxStyle = NotificationCompat.InboxStyle()
                    .setBigContentTitle(
                        context.getString(
                            R.string.notif_changeset_big_title,
                            count
                        )
                    )
                    .setSummaryText(context.getString(R.string.notif_changeset_summary, count))

                newChangesets.forEach { cs ->
                    val comment =
                        cs.tags?.get("comment")
                            ?: context.getString(R.string.no_comment_placeholder)
                    inboxStyle.addLine("${cs.user}: $comment")
                }

                val builder = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(android.R.drawable.ic_dialog_map)
                    .setContentTitle(context.getString(R.string.notif_changeset_content_title))
                    .setContentText(bodyText)
                    .setStyle(inboxStyle)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)

                if (autoDismissHours > 0) {
                    builder.setTimeoutSafe(autoDismissHours * 60 * 60 * 1000L)
                }

                notificationManager.notify(NOTIFICATION_ID, builder.build())
            }
        } catch (e: SecurityException) {
            Timber.e(e, "SecurityException while showing notification")
        }
    }

    fun sendNewMapperNotification(
        newcomers: List<Triple<Long, String, String>>,
        autoDismissHours: Int = 0,
        quietHours: Boolean = false
    ) {
        sendUserNotification(
            users = newcomers,
            notificationId = NEW_USER_NOTIFICATION_ID,
            autoDismissHours = autoDismissHours,
            quietHours = quietHours,
            titleRes = R.string.notif_new_mapper_title,
            textRes = R.string.notif_new_mapper_text,
            pluralTitleRes = R.string.notif_new_mappers_plural_title,
            pluralTextRes = R.string.notif_new_mappers_plural_text,
            contentTitleRes = R.string.notif_new_mappers_content_title
        )
    }

    fun sendFirstSightingNotification(
        users: List<Triple<Long, String, String>>,
        autoDismissHours: Int = 0,
        quietHours: Boolean = false
    ) {
        sendUserNotification(
            users = users,
            notificationId = FIRST_SIGHTING_NOTIFICATION_ID,
            autoDismissHours = autoDismissHours,
            quietHours = quietHours,
            titleRes = R.string.notif_first_sighting_title,
            textRes = R.string.notif_first_sighting_text,
            pluralTitleRes = R.string.notif_first_sightings_plural_title,
            pluralTextRes = R.string.notif_first_sightings_plural_text,
            contentTitleRes = R.string.notif_first_sightings_content_title
        )
    }

    private fun sendUserNotification(
        users: List<Triple<Long, String, String>>,
        notificationId: Int,
        autoDismissHours: Int,
        quietHours: Boolean,
        @StringRes titleRes: Int,
        @StringRes textRes: Int,
        @StringRes pluralTitleRes: Int,
        @StringRes pluralTextRes: Int,
        @StringRes contentTitleRes: Int
    ) {
        if (users.isEmpty()) return

        val channelId = if (isQuietNow(quietHours)) {
            SILENT_NEW_MAPPER_CHANNEL
        } else {
            NEW_MAPPER_CHANNEL
        }

        if (Build.VERSION.SDK_INT >= 33) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Timber.w("Missing POST_NOTIFICATIONS permission. Notification not sent.")
                return
            }
        }

        val areaName = users.first().third
        if (users.size == 1) {
            val (uid, username, _) = users.first()

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("DEEP_LINK_USER_ID", uid.toString())
            }
            val pendingIntent: PendingIntent = PendingIntent.getActivity(
                context,
                uid.toInt(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(titleRes))
                .setContentText(context.getString(textRes, username, areaName))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (autoDismissHours > 0) {
                builder.setTimeoutSafe(autoDismissHours * 60 * 60 * 1000L)
            }

            NotificationManagerCompat.from(context)
                .notify(notificationId, builder.build())
        } else {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent: PendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val inboxStyle = NotificationCompat.InboxStyle()
                .setBigContentTitle(context.getString(contentTitleRes))
                .setSummaryText(areaName)
            users.forEach { (_, username, _) ->
                inboxStyle.addLine(username)
            }

            val usernames = users.joinToString(", ") { it.second }
            val bodyText = context.getString(pluralTextRes, users.size, usernames)

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(pluralTitleRes, users.size))
                .setContentText(bodyText)
                .setStyle(inboxStyle)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (autoDismissHours > 0) {
                builder.setTimeoutSafe(autoDismissHours * 60 * 60 * 1000L)
            }

            NotificationManagerCompat.from(context)
                .notify(notificationId, builder.build())
        }
    }
}
