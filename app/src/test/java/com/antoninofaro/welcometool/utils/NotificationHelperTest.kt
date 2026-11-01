package com.antoninofaro.welcometool.utils

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.antoninofaro.welcometool.R
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = Application::class)
class NotificationHelperTest {

    private val application = RuntimeEnvironment.getApplication()
    private val notificationManager =
        application.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private lateinit var helper: NotificationHelper

    @Before
    fun setup() {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        helper = NotificationHelper(application)
    }

    @Test
    fun `createNotificationChannel registers three channels with human names`() {
        helper.createNotificationChannel()

        val channels = notificationManager.notificationChannels
            .filter { it.id != NotificationHelper.TEST_CHANNEL_ID }

        assertThat(channels.map { it.id }).containsExactly(
            NotificationHelper.CHANNEL_ID,
            NotificationHelper.NEW_MAPPER_CHANNEL,
            NotificationHelper.FIRST_SIGHTING_CHANNEL
        )
        assertThat(channels.map { it.name.toString() }).containsExactly(
            application.getString(R.string.channel_changesets_name),
            application.getString(R.string.channel_new_mapper_name),
            application.getString(R.string.channel_first_sighting_name)
        )
        assertThat(channels.none { it.importance == NotificationManager.IMPORTANCE_LOW }).isTrue()
    }

    @Test
    fun `createNotificationChannel deletes the quiet hours channels`() {
        notificationManager.createNotificationChannel(
            NotificationChannel("osm_updates_channel_silent", "old", NotificationManager.IMPORTANCE_LOW)
        )
        notificationManager.createNotificationChannel(
            NotificationChannel("NEW_MAPPER_CHANNEL_SILENT", "old", NotificationManager.IMPORTANCE_LOW)
        )

        helper.createNotificationChannel()

        val ids = notificationManager.notificationChannels.map { it.id }
        assertThat(ids).doesNotContain("osm_updates_channel_silent")
        assertThat(ids).doesNotContain("NEW_MAPPER_CHANNEL_SILENT")
    }

    @Test
    fun `individual changeset notifications are grouped under one summary`() {
        helper.sendNewChangesetsNotification(
            DebugNotificationSamples.changesets().take(3),
            individual = true
        )

        val notifications = notificationManager.activeNotifications.map { it.notification }
        assertThat(notifications).hasSize(4)
        assertThat(notifications.all { it.group == "group_changesets" }).isTrue()
        assertThat(notifications.count { it.isGroupSummary() }).isEqualTo(1)
        assertThat(notificationManager.activeNotifications.map { it.id })
            .contains(NotificationHelper.NOTIFICATION_ID)
    }

    @Test
    fun `summary is posted alone when individual notifications are off`() {
        helper.sendNewChangesetsNotification(
            DebugNotificationSamples.changesets().take(3),
            individual = false
        )

        assertThat(notificationManager.activeNotifications.map { it.id })
            .containsExactly(NotificationHelper.NOTIFICATION_ID)
    }

    @Test
    fun `changeset notification carries the changeset copy`() {
        helper.sendNewChangesetsNotification(DebugNotificationSamples.changesets().take(1))

        val notification = notificationManager.activeNotifications.single().notification
        assertThat(notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            .isEqualTo(application.getString(R.string.notif_changeset_content_title))
    }

    @Test
    fun `newcomer and first sighting use different channels`() {
        val users = DebugNotificationSamples.users("Area")
        helper.sendNewMapperNotification(users)
        helper.sendFirstSightingNotification(users)

        val byId = notificationManager.activeNotifications.associateBy { it.id }
        assertThat(byId.getValue(NotificationHelper.NEW_USER_NOTIFICATION_ID).notification.channelId)
            .isEqualTo(NotificationHelper.NEW_MAPPER_CHANNEL)
        assertThat(
            byId.getValue(NotificationHelper.FIRST_SIGHTING_NOTIFICATION_ID).notification.channelId
        ).isEqualTo(NotificationHelper.FIRST_SIGHTING_CHANNEL)
        assertThat(byId.values.map { it.notification.channelId })
            .doesNotContain(NotificationHelper.TEST_CHANNEL_ID)
    }

    @Test
    fun `notify is skipped without POST_NOTIFICATIONS permission`() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        helper.sendNewChangesetsNotification(DebugNotificationSamples.changesets().take(1))
        helper.sendNewMapperNotification(DebugNotificationSamples.users("Area"))

        assertThat(notificationManager.activeNotifications).isEmpty()
    }

    // NotificationCompat sets FLAG_GROUP_SUMMARY; there is no public isGroupSummary() helper.
    private fun Notification.isGroupSummary(): Boolean = flags and Notification.FLAG_GROUP_SUMMARY != 0
}
