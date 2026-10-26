package com.antoninofaro.welcometool.ui.screens.changesets

import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.local.dao.ChangesetDao
import com.antoninofaro.welcometool.data.model.ChangedElementGroup
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.repository.AppSettings
import com.antoninofaro.welcometool.data.repository.OsmChaRepository
import com.antoninofaro.welcometool.data.repository.OsmRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.domain.ChangesetSyncManager
import com.antoninofaro.welcometool.utils.ConnectivityObserver
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ChangesetsViewModelTest {

    private val changesetDao = mock<ChangesetDao>()
    private val osmRepository = mock<OsmRepository>()
    private val syncManager = mock<ChangesetSyncManager>()
    private val osmChaRepository = mock<OsmChaRepository>()
    private val settingsRepository = mock<SettingsRepository>()
    private val connectivityObserver = mock<ConnectivityObserver>()

    private val testDispatcher = StandardTestDispatcher()
    private val isOnlineFlow = MutableStateFlow(true)
    private val appSettings = AppSettings(
        isLoaded = true,
        defaultBBox = "10.0,40.0,11.0,41.0",
        defaultAreaName = "Palermo"
    )

    private lateinit var viewModel: ChangesetsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        whenever(settingsRepository.settingsFlow).thenReturn(flowOf(appSettings))
        whenever(connectivityObserver.isOnline).thenReturn(isOnlineFlow)

        runBlocking {
            whenever(changesetDao.getChangesetsForBBoxPage(any(), any(), any())).thenReturn(
                emptyList()
            )
            whenever(
                changesetDao.getChangesetsForBBoxFiltered(
                    bbox = any(),
                    ignoreBBox = any(),
                    userFilter = any(),
                    uidFilter = any(),
                    searchTerm = any(),
                    filterReviewRequested = any(),
                    filterAnomalies = any(),
                    filterOnlyOpen = any(),
                    filterHasComments = any(),
                    filterOsmchaReviewMode = any(),
                    limit = any(),
                    offset = any()
                )
            ).thenReturn(emptyList())
        }

        viewModel = ChangesetsViewModel(
            changesetDao = changesetDao,
            osmRepository = osmRepository,
            syncManager = syncManager,
            osmChaRepository = osmChaRepository,
            settingsRepository = settingsRepository,
            connectivityObserver = connectivityObserver
        )
    }

    @After
    fun cleanup() {
        Dispatchers.resetMain()
    }

    @Test
    fun `updateUserFilter sets filter and resets includeOutsideBBox if user filter removed`() =
        runTest {
            // Given user filter active
            viewModel.updateUserFilter("Mario")
            advanceUntilIdle()

            assertThat(viewModel.uiState.value.userFilter).isEqualTo("Mario")

            // Toggle include outside bbox
            viewModel.toggleIncludeOutsideBBox()
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.includeOutsideBBox).isTrue()

            // Clear user filter
            viewModel.updateUserFilter(null)
            advanceUntilIdle()

            assertThat(viewModel.uiState.value.userFilter).isEmpty()
            assertThat(viewModel.uiState.value.includeOutsideBBox).isFalse()
        }

    @Test
    fun `loadMoreFromNetwork targets user when userFilter is active`() = runTest {
        // Given user filter active
        viewModel.updateUserFilter("Mario")
        advanceUntilIdle()

        whenever(
            osmRepository.fetchUserChangesets(
                userId = eq(null),
                bbox = eq("10.0,40.0,11.0,41.0"),
                username = eq("Mario"),
                timeRange = anyOrNull(),
                limit = eq(100)
            )
        ).thenReturn(Result.Success(emptyList()))

        // When
        viewModel.loadMoreFromNetwork()
        advanceUntilIdle()

        // Then
        verify(osmRepository).fetchUserChangesets(
            userId = eq(null),
            bbox = eq("10.0,40.0,11.0,41.0"),
            username = eq("Mario"),
            timeRange = anyOrNull(),
            limit = eq(100)
        )
        verify(osmRepository, never()).fetchRecentChangesets(any(), any(), any())
    }

    @Test
    fun `loadMoreFromNetwork includes outside bbox when includeOutsideBBox is true`() = runTest {
        viewModel.updateUserFilter("Mario")
        viewModel.toggleIncludeOutsideBBox()
        advanceUntilIdle()

        whenever(
            osmRepository.fetchUserChangesets(
                userId = eq(null),
                bbox = eq(null),
                username = eq("Mario"),
                timeRange = anyOrNull(),
                limit = eq(100)
            )
        ).thenReturn(Result.Success(emptyList()))

        viewModel.loadMoreFromNetwork()
        advanceUntilIdle()

        verify(osmRepository).fetchUserChangesets(
            userId = eq(null),
            bbox = eq(null),
            username = eq("Mario"),
            timeRange = anyOrNull(),
            limit = eq(100)
        )
    }

    @Test
    fun `onChangesetListOpened fetches diff details for the newest changesets`() = runTest {
        advanceUntilIdle()

        val entity = ChangesetEntity(
            id = 42L,
            bbox = "10.0,40.0,11.0,41.0",
            createdAt = "2026-10-25T10:00:00Z",
            closedAt = "2026-10-25T10:05:00Z",
            open = false,
            user = "Mario",
            uid = 7L,
            minLat = 40.0,
            minLon = 10.0,
            maxLat = 41.0,
            maxLon = 11.0,
            numChanges = 5,
            commentsCount = 0,
            tagsJson = null
        )

        whenever(
            changesetDao.getChangesetsForBBoxFiltered(
                bbox = any(),
                ignoreBBox = any(),
                userFilter = any(),
                uidFilter = any(),
                searchTerm = any(),
                filterReviewRequested = any(),
                filterAnomalies = any(),
                filterOnlyOpen = any(),
                filterHasComments = any(),
                filterOsmchaReviewMode = any(),
                limit = any(),
                offset = any()
            )
        ).thenReturn(listOf(entity))
        viewModel.loadLocalChangesets(reset = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.changesets).hasSize(1)

        whenever(settingsRepository.settingsFlow).thenReturn(
            flowOf(appSettings.copy(fetchChangesetDiffs = true))
        )
        whenever(osmRepository.fetchChangesetDownload(entity.id))
            .thenReturn(Result.Success(ChangedElementGroup()))

        viewModel.onChangesetListOpened()
        advanceUntilIdle()

        verify(osmRepository).fetchChangesetDownload(entity.id)
    }

    @Test
    fun `onChangesetListOpened refreshes open changesets already checked`() = runTest {
        advanceUntilIdle()

        val entity = ChangesetEntity(
            id = 43L,
            bbox = "10.0,40.0,11.0,41.0",
            createdAt = "2026-10-25T10:00:00Z",
            closedAt = null,
            open = true,
            user = "Mario",
            uid = 7L,
            minLat = 40.0,
            minLon = 10.0,
            maxLat = 41.0,
            maxLon = 11.0,
            numChanges = 5,
            commentsCount = 0,
            tagsJson = null,
            createCount = 3,
            modifyCount = 2,
            deleteCount = 0,
            isOsmchaChecked = true,
            // refreshed by a previous diff sync more than DIFF_SYNC_MIN_INTERVAL_MS ago
            lastUpdated = System.currentTimeMillis() - 10 * 60 * 1000L
        )

        whenever(
            changesetDao.getChangesetsForBBoxFiltered(
                bbox = any(),
                ignoreBBox = any(),
                userFilter = any(),
                uidFilter = any(),
                searchTerm = any(),
                filterReviewRequested = any(),
                filterAnomalies = any(),
                filterOnlyOpen = any(),
                filterHasComments = any(),
                filterOsmchaReviewMode = any(),
                limit = any(),
                offset = any()
            )
        ).thenReturn(listOf(entity))
        viewModel.loadLocalChangesets(reset = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.changesets).hasSize(1)

        whenever(settingsRepository.settingsFlow).thenReturn(
            flowOf(appSettings.copy(fetchChangesetDiffs = true))
        )
        whenever(osmRepository.fetchChangesetDownload(entity.id))
            .thenReturn(Result.Success(ChangedElementGroup()))

        viewModel.onChangesetListOpened()
        advanceUntilIdle()

        verify(osmRepository).fetchChangesetDownload(entity.id)
    }

    @Test
    fun `refreshChangesetDetails does not download the diff file`() = runTest {
        advanceUntilIdle()

        whenever(osmRepository.fetchChangesetById(43L)).thenReturn(
            Result.Success(
                OsmChangeset(
                    id = 43L,
                    createdAt = "2026-10-25T10:00:00Z",
                    open = true,
                    user = "Mario",
                    uid = 7L
                )
            )
        )

        viewModel.refreshChangesetDetails(43L)
        advanceUntilIdle()

        // Metadata is refreshed; the .osc download is left to onExpandElements.
        verify(osmRepository).fetchChangesetById(43L)
        verify(osmRepository, never()).fetchChangesetDownload(any())
    }

    private fun createChangesetEntity(id: Long, createdAt: String): ChangesetEntity {
        return ChangesetEntity(
            id = id,
            bbox = "10.0,40.0,11.0,41.0",
            createdAt = createdAt,
            closedAt = createdAt,
            open = false,
            user = "Mario",
            uid = 7L,
            minLat = 40.0,
            minLon = 10.0,
            maxLat = 41.0,
            maxLon = 11.0,
            numChanges = 3,
            commentsCount = 0,
            tagsJson = null
        )
    }

    @Test
    fun `loadMoreFromNetwork shows the older changesets it downloaded`() = runTest {
        advanceUntilIdle()
        viewModel.loadLocalChangesets(reset = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.hasReachedEnd).isTrue()

        val older = createChangesetEntity(44L, "2026-10-20T10:00:00Z")

        whenever(osmRepository.fetchRecentChangesets(any(), anyOrNull(), any()))
            .thenReturn(
                Result.Success(
                    listOf(
                        OsmChangeset(
                            id = 44L,
                            createdAt = "2026-10-20T10:00:00Z",
                            closedAt = "2026-10-20T10:05:00Z",
                            user = "Mario",
                            uid = 7L,
                            minLat = 40.0,
                            minLon = 10.0,
                            maxLat = 41.0,
                            maxLon = 11.0,
                            numChanges = 3
                        )
                    )
                )
            )
        whenever(
            changesetDao.getChangesetsForBBoxFiltered(
                bbox = any(),
                ignoreBBox = any(),
                userFilter = any(),
                uidFilter = any(),
                searchTerm = any(),
                filterReviewRequested = any(),
                filterAnomalies = any(),
                filterOnlyOpen = any(),
                filterHasComments = any(),
                filterOsmchaReviewMode = any(),
                limit = any(),
                offset = any()
            )
        ).thenReturn(listOf(older))

        viewModel.loadMoreFromNetwork()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isPaging).isFalse()
        assertThat(viewModel.uiState.value.changesets.map { it.entity.id }).containsExactly(44L)
    }

    @Test
    fun `onChangesetListOpened picks up changesets added while the screen was closed`() = runTest {
        advanceUntilIdle()
        val recent = createChangesetEntity(50L, "2026-10-25T10:00:00Z")
        val history = createChangesetEntity(51L, "2026-10-20T10:00:00Z")

        whenever(
            changesetDao.getChangesetsForBBoxFiltered(
                bbox = any(),
                ignoreBBox = any(),
                userFilter = any(),
                uidFilter = any(),
                searchTerm = any(),
                filterReviewRequested = any(),
                filterAnomalies = any(),
                filterOnlyOpen = any(),
                filterHasComments = any(),
                filterOsmchaReviewMode = any(),
                limit = any(),
                offset = eq(0)
            )
        ).thenReturn(listOf(recent))
        viewModel.loadLocalChangesets(reset = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.hasReachedEnd).isTrue()

        whenever(
            changesetDao.getChangesetsForBBoxFiltered(
                bbox = any(),
                ignoreBBox = any(),
                userFilter = any(),
                uidFilter = any(),
                searchTerm = any(),
                filterReviewRequested = any(),
                filterAnomalies = any(),
                filterOnlyOpen = any(),
                filterHasComments = any(),
                filterOsmchaReviewMode = any(),
                limit = any(),
                offset = eq(1)
            )
        ).thenReturn(listOf(history))

        viewModel.onChangesetListOpened()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.changesets.map { it.entity.id })
            .containsExactly(50L, 51L)
    }
}
