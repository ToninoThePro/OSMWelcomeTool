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
import com.antoninofaro.welcometool.BuildConfig
import com.antoninofaro.welcometool.MainActivity
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.OsmChangeset
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class NotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    companion object {
        const val CHANNEL_ID = "osm_updates_channel"
        const val NEW_MAPPER_CHANNEL = "NEW_MAPPER_CHANNEL"
        const val FIRST_SIGHTING_CHANNEL = "first_sighting_channel"
        const val TEST_CHANNEL_ID = "debug_test_channel"

        // Channels of the removed quiet-hours feature: kept only to delete them from the system.
        private const val LEGACY_SILENT_CHANNEL_ID = "osm_updates_channel_silent"
        private const val LEGACY_SILENT_MAPPER_CHANNEL = "NEW_MAPPER_CHANNEL_SILENT"

        const val NOTIFICATION_ID = 1001
        const val NEW_USER_NOTIFICATION_ID = 2001
        const val FIRST_SIGHTING_NOTIFICATION_ID = 2002

        private const val CHANGESET_GROUP = "group_changesets"
        private const val TEST_NOTIFICATION_ID = 999
    }

    private fun NotificationCompat.Builder.setTimeoutSafe(timeoutMs: Long) {
        if (Build.VERSION.SDK_INT >= 26) {
            setTimeoutAfter(timeoutMs)
        }
    }

    fun createNotificationChannel() {
        createChannel(
            CHANNEL_ID,
            R.string.channel_changesets_name,
            R.string.channel_changesets_desc
        )
        createChannel(
            NEW_MAPPER_CHANNEL,
            R.string.channel_new_mapper_name,
            R.string.channel_new_mapper_desc
        )
        createChannel(
            FIRST_SIGHTING_CHANNEL,
            R.string.channel_first_sighting_name,
            R.string.channel_first_sighting_desc
        )
        if (BuildConfig.DEBUG) {
            createChannel(
                TEST_CHANNEL_ID,
                R.string.channel_test_name,
                R.string.channel_test_desc
            )
        }

        // Renaming reuses the channel IDs, but the quiet-hours channels would stay orphaned in the
        // system settings forever: deleteNotificationChannel is the only way to remove them.
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.deleteNotificationChannel(LEGACY_SILENT_CHANNEL_ID)
        notificationManager.deleteNotificationChannel(LEGACY_SILENT_MAPPER_CHANNEL)
    }

    private fun createChannel(
        id: String,
        @StringRes nameRes: Int,
        @StringRes descRes: Int
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            id,
            context.getString(nameRes),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(descRes)
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun sendTestNotification() {
        val builder = NotificationCompat.Builder(context, TEST_CHANNEL_ID)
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
                notify(TEST_NOTIFICATION_ID, builder.build())
            }
        } catch (e: SecurityException) {
            Timber.e(e, "SecurityException while showing test notification")
        }
    }

    fun sendNewChangesetsNotification(
        newChangesets: List<OsmChangeset>,
        individual: Boolean = false,
        autoDismissHours: Int = 0
    ) {
        val channelId = CHANNEL_ID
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
                        .setSmallIcon(R.drawable.ic_notif_changeset)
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
                        .setGroup(CHANGESET_GROUP)
                        // Only the summary alerts: 10 separate sounds would be unusable.
                        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)

                    if (autoDismissHours > 0) {
                        builder.setTimeoutSafe(autoDismissHours * 60 * 60 * 1000L)
                    }

                    notificationManager.notify(cs.id.toInt(), builder.build())
                }
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("DEEP_LINK_CHANGESETS_TAB", true)
            }
            val pendingIntent: PendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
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

            val summaryBuilder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notif_changeset)
                .setContentTitle(context.getString(R.string.notif_changeset_content_title))
                .setContentText(bodyText)
                .setStyle(inboxStyle)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setGroup(CHANGESET_GROUP)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)

            if (autoDismissHours > 0) {
                summaryBuilder.setTimeoutSafe(autoDismissHours * 60 * 60 * 1000L)
            }

            // Children first, summary last: posting the summary first can make it vanish when the
            // children arrive on some OEMs.
            notificationManager.notify(NOTIFICATION_ID, summaryBuilder.build())
        } catch (e: SecurityException) {
            Timber.e(e, "SecurityException while showing notification")
        }
    }

    fun sendNewMapperNotification(
        newcomers: List<Triple<Long, String, String>>,
        autoDismissHours: Int = 0
    ) {
        sendUserNotification(
            users = newcomers,
            channelId = NEW_MAPPER_CHANNEL,
            iconRes = R.drawable.ic_notif_new_mapper,
            notificationId = NEW_USER_NOTIFICATION_ID,
            autoDismissHours = autoDismissHours,
            titleRes = R.string.notif_new_mapper_title,
            textRes = R.string.notif_new_mapper_text,
            pluralTitleRes = R.string.notif_new_mappers_plural_title,
            pluralTextRes = R.string.notif_new_mappers_plural_text,
            contentTitleRes = R.string.notif_new_mappers_content_title
        )
    }

    fun sendFirstSightingNotification(
        users: List<Triple<Long, String, String>>,
        autoDismissHours: Int = 0
    ) {
        sendUserNotification(
            users = users,
            channelId = FIRST_SIGHTING_CHANNEL,
            iconRes = R.drawable.ic_notif_first_sighting,
            notificationId = FIRST_SIGHTING_NOTIFICATION_ID,
            autoDismissHours = autoDismissHours,
            titleRes = R.string.notif_first_sighting_title,
            textRes = R.string.notif_first_sighting_text,
            pluralTitleRes = R.string.notif_first_sightings_plural_title,
            pluralTextRes = R.string.notif_first_sightings_plural_text,
            contentTitleRes = R.string.notif_first_sightings_content_title
        )
    }

    private fun sendUserNotification(
        users: List<Triple<Long, String, String>>,
        channelId: String,
        iconRes: Int,
        notificationId: Int,
        autoDismissHours: Int,
        @StringRes titleRes: Int,
        @StringRes textRes: Int,
        @StringRes pluralTitleRes: Int,
        @StringRes pluralTextRes: Int,
        @StringRes contentTitleRes: Int
    ) {
        if (users.isEmpty()) return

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
                .setSmallIcon(iconRes)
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
                notificationId,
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
                .setSmallIcon(iconRes)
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
