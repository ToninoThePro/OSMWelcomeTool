package com.antoninofaro.welcometool.worker

import android.content.Context
import com.antoninofaro.welcometool.data.entity.UserEntity
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.repository.AppSettings
import com.antoninofaro.welcometool.data.repository.NotifiedUserStorage
import com.antoninofaro.welcometool.data.repository.OsmRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.data.repository.WelcomedUserStorage
import com.antoninofaro.welcometool.domain.ChangesetSyncManager
import com.antoninofaro.welcometool.utils.NotificationHelper
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class OsmSyncWorkerTest {

    @Mock
    private lateinit var syncManager: ChangesetSyncManager

    @Mock
    private lateinit var osmRepository: OsmRepository

    @Mock
    private lateinit var userDao: com.antoninofaro.welcometool.data.local.dao.UserDao

    @Mock
    private lateinit var settingsRepository: SettingsRepository

    @Mock
    private lateinit var notificationHelper: NotificationHelper

    @Mock
    private lateinit var notifiedUserStorage: NotifiedUserStorage

    @Mock
    private lateinit var welcomedUserStorage: WelcomedUserStorage

    @Mock
    private lateinit var cacheSizeCalculator:
        com.antoninofaro.welcometool.data.cache.CacheSizeCalculator

    private lateinit var settingsFlow: MutableStateFlow<AppSettings>

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        settingsFlow = MutableStateFlow(AppSettings())
        whenever(settingsRepository.settingsFlow).thenReturn(settingsFlow)
    }

    @Test
    fun `worker executes Phase A and Phase B sync successfully`() = runTest {
        settingsFlow.value = AppSettings(lastKnownChangesetDate = "2026-06-15T12:00:00Z")
        val batch = listOf(
            cs(102, "2026-06-16T00:00:00Z"),
            cs(101, "2026-06-15T12:00:00Z"),
            cs(100, "2026-06-15T10:00:00Z")
        )
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))

        val result = doWorkSync()

        assertThat(result).isEqualTo(androidx.work.ListenableWorker.Result.success())
        verify(syncManager, times(1)).executePhaseA(any(), any(), any(), any(), any(), any())
        verify(syncManager, times(1)).executePhaseB(any(), eq(false), any())
    }

    @Test
    fun `fetch returns Error Result triggers retry`() = runTest {
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Error(RuntimeException("network error")))

        val result = doWorkSync()

        assertThat(result).isEqualTo(androidx.work.ListenableWorker.Result.retry())
    }

    @Test(expected = CancellationException::class)
    fun `CancellationException propagates`() = runTest {
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenThrow(CancellationException("worker cancelled"))

        doWorkSync()
    }

    @Test
    fun `checkNewChangesets updates last known when maxId increases`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetDate = "2026-06-10T00:00:00Z",
            lastKnownChangesetId = 50L,
            showNewChangesetNotifications = false
        )
        val batch = listOf(
            cs(200, "2026-06-20T00:00:00Z"),
            cs(150, "2026-06-15T00:00:00Z")
        )
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))

        doWorkSync()

        verify(settingsRepository).updateLastKnownChangesetId(200L)
        verify(settingsRepository).updateLastKnownChangesetDate("2026-06-20T00:00:00Z")
    }

    @Test
    fun `checkNewChangesets does nothing when maxId not increased`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetDate = "2026-06-20T00:00:00Z",
            lastKnownChangesetId = 200L,
            showNewChangesetNotifications = false
        )
        val batch = listOf(cs(150, "2026-06-15T00:00:00Z"), cs(100, "2026-06-10T00:00:00Z"))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))

        doWorkSync()

        verify(settingsRepository, never()).updateLastKnownChangesetId(any())
    }

    @Test
    fun `checkNewChangesets sends notification when enabled`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetDate = "2026-06-10T00:00:00Z",
            lastKnownChangesetId = 50L,
            showNewChangesetNotifications = true,
            individualChangesetNotifications = true
        )
        val batch = listOf(cs(200, "2026-06-20T00:00:00Z"))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))

        doWorkSync()

        verify(notificationHelper).createNotificationChannel()
        verify(notificationHelper).sendNewChangesetsNotification(any(), eq(true), eq(0))
    }

    @Test
    fun `checkNewChangesets skips notification when lastKnownId is 0 (initial scan)`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetDate = "2026-06-10T00:00:00Z",
            lastKnownChangesetId = 0L,
            showNewChangesetNotifications = true
        )
        val batch = listOf(cs(200, "2026-06-20T00:00:00Z"))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))

        doWorkSync()

        verify(notificationHelper, never()).createNotificationChannel()
        verify(
            notificationHelper,
            never()
        ).sendNewChangesetsNotification(any(), any(), any())
    }

    @Test
    fun `worker fetches new mapper profiles in one batched request`() = runTest {
        settingsFlow.value = AppSettings(showNotifications = true)
        val batch = listOf(
            cs(102, "2026-06-15T13:00:00Z", uid = 7L),
            cs(101, "2026-06-15T12:00:00Z", uid = 8L)
        )
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))
        whenever(notifiedUserStorage.getAllNotifiedIds()).thenReturn(emptySet())
        whenever(welcomedUserStorage.getAllWelcomedIds()).thenReturn(emptySet())
        whenever(userDao.getUsersByIdsChunked(any())).thenReturn(emptyList())
        whenever(osmRepository.fetchUsersDetails(any()))
            .thenReturn(Result.Success(emptyList()))

        doWorkSync()

        verify(osmRepository, times(1)).fetchUsersDetails(any())
        verify(osmRepository, never()).fetchUserDetail(any())
    }

    @Test
    fun `worker skips the sync when the last one ran less than ten minutes ago`() = runTest {
        settingsFlow.value = AppSettings(
            lastSyncStartTimeMs = System.currentTimeMillis() - 60_000L
        )

        val result = doWorkSync()

        assertThat(result).isEqualTo(androidx.work.ListenableWorker.Result.success())
        verify(syncManager, never()).executePhaseA(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `novice-only changeset notifications skip established users`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetDate = "2026-06-10T00:00:00Z",
            lastKnownChangesetId = 50L,
            showNewChangesetNotifications = true,
            notifyOnNoviceChangesetsOnly = true
        )
        val batch = listOf(cs(200, "2026-06-20T00:00:00Z", uid = 7L))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))
        whenever(notifiedUserStorage.getAllNotifiedIds()).thenReturn(emptySet())
        whenever(welcomedUserStorage.getAllWelcomedIds()).thenReturn(emptySet())
        whenever(userDao.getUsersByIdsChunked(any()))
            .thenReturn(listOf(userEntity(7L, isNewcomer = false)))

        doWorkSync()

        verify(notificationHelper, never())
            .sendNewChangesetsNotification(any(), any(), any())
    }

    @Test
    fun `first sighting notifies users missing from Room`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetId = 50L,
            showNotifications = true,
            notifyOnNewUserAreaActivity = false,
            notifyOnFirstUserSighting = true
        )
        val batch = listOf(cs(200, "2026-06-20T00:00:00Z", uid = 7L))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))
        whenever(notifiedUserStorage.getAllNotifiedIds()).thenReturn(emptySet())
        whenever(welcomedUserStorage.getAllWelcomedIds()).thenReturn(emptySet())
        whenever(userDao.getUsersByIdsChunked(any())).thenReturn(emptyList())
        whenever(osmRepository.fetchUsersDetails(any()))
            .thenReturn(Result.Success(listOf(osmUser(7L))))

        doWorkSync()

        verify(notificationHelper).sendFirstSightingNotification(any(), eq(0))
        verify(notificationHelper, never()).sendNewMapperNotification(any(), any())
    }

    @Test
    fun `novice user wins over first sighting for the same user`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetId = 50L,
            showNotifications = true,
            notifyOnNewUserAreaActivity = true,
            notifyOnFirstUserSighting = true
        )
        val batch = listOf(cs(200, "2026-06-20T00:00:00Z", uid = 7L))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))
        whenever(notifiedUserStorage.getAllNotifiedIds()).thenReturn(emptySet())
        whenever(welcomedUserStorage.getAllWelcomedIds()).thenReturn(emptySet())
        whenever(userDao.getUsersByIdsChunked(any())).thenReturn(emptyList())
        whenever(osmRepository.fetchUsersDetails(any()))
            .thenReturn(Result.Success(listOf(newcomer(7L))))

        doWorkSync()

        verify(notificationHelper).sendNewMapperNotification(any(), any())
        verify(notificationHelper, never()).sendFirstSightingNotification(any(), any())
    }

    @Test
    fun `mapper alerts stay off when the users master toggle is off`() = runTest {
        settingsFlow.value = AppSettings(
            lastKnownChangesetId = 50L,
            showNotifications = false,
            showNewChangesetNotifications = true,
            notifyOnNoviceChangesetsOnly = true
        )
        val batch = listOf(cs(200, "2026-06-20T00:00:00Z", uid = 7L))
        whenever(syncManager.executePhaseA(any(), any(), any(), any(), any(), any()))
            .thenReturn(Result.Success(batch))
        whenever(notifiedUserStorage.getAllNotifiedIds()).thenReturn(emptySet())
        whenever(welcomedUserStorage.getAllWelcomedIds()).thenReturn(emptySet())
        whenever(userDao.getUsersByIdsChunked(any())).thenReturn(emptyList())
        whenever(osmRepository.fetchUsersDetails(any()))
            .thenReturn(Result.Success(listOf(newcomer(7L))))

        doWorkSync()

        verify(notificationHelper, never()).sendNewMapperNotification(any(), any())
    }

    private fun userEntity(id: Long, isNewcomer: Boolean) = UserEntity(
        id = id,
        displayName = "user$id",
        accountCreated = "2015-01-01T00:00:00Z",
        description = null,
        accountAge = 0L,
        isNewcomer = isNewcomer,
        isReturning = false,
        isPowerUser = false,
        totalEdits = 0,
        firstChangesetDate = null,
        lastActiveDate = null,
        osmchaLikes = 0,
        osmchaDislikes = 0
    )

    private fun osmUser(id: Long) = OsmUser(
        id = id,
        displayName = "user$id",
        accountCreated = "2015-01-01T00:00:00Z"
    )

    private fun newcomer(id: Long) = OsmUser(
        id = id,
        displayName = "user$id",
        accountCreated = java.time.Instant.now()
            .minusSeconds(10L * 24 * 60 * 60)
            .toString()
    )

    private suspend fun doWorkSync(): androidx.work.ListenableWorker.Result {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication() as Context
        val worker = OsmSyncWorker(
            appContext = ctx,
            workerParams = mock(),
            syncManager = syncManager,
            osmRepository = osmRepository,
            userDao = userDao,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            notifiedUserStorage = notifiedUserStorage,
            welcomedUserStorage = welcomedUserStorage,
            cacheSizeCalculator = cacheSizeCalculator
        )
        return worker.doWork()
    }

    private fun cs(id: Long, createdAt: String, uid: Long = 1L): OsmChangeset = OsmChangeset(id = id, createdAt = createdAt, uid = uid, user = "user$uid")
}
