package com.antoninofaro.welcometool.ui.screens.changesets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.local.dao.ChangesetDao
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.repository.OsmChaRepository
import com.antoninofaro.welcometool.data.repository.OsmRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.ui.components.isSuspectReason
import com.antoninofaro.welcometool.utils.ConnectivityObserver
import com.antoninofaro.welcometool.utils.Constants
import com.antoninofaro.welcometool.utils.intersectsBBox
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import timber.log.Timber

@HiltViewModel
class ChangesetsViewModel @Inject constructor(
    private val changesetDao: ChangesetDao,
    private val osmRepository: OsmRepository,
    private val syncManager: com.antoninofaro.welcometool.domain.ChangesetSyncManager,
    private val osmChaRepository: OsmChaRepository,
    private val settingsRepository: SettingsRepository,
    private val connectivityObserver: ConnectivityObserver
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChangesetsUiState())
    val uiState: StateFlow<ChangesetsUiState> = _uiState.asStateFlow()

    private val PAGE_SIZE = 100
    private val DIFF_SYNC_MIN_INTERVAL_MS = 5 * 60 * 1000L

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                val isOsmchaEnabled =
                    settings.osmchaToken.isNotBlank() && settings.fetchChangesetDetailsFromOsmcha
                val hasBBoxChanged = _uiState.value.selectedBBox != settings.defaultBBox ||
                    _uiState.value.selectedAreaName != settings.defaultAreaName
                _uiState.value = _uiState.value.copy(
                    isOsmchaEnabled = isOsmchaEnabled
                )
                if (settings.isLoaded && hasBBoxChanged) {
                    val newBBox = settings.defaultBBox
                    val newName = settings.defaultAreaName
                    _uiState.value = _uiState.value.copy(
                        selectedBBox = newBBox,
                        selectedAreaName = newName
                    )
                    loadLocalChangesets(reset = true)
                    val existing = changesetDao.getChangesetsForBBoxPage(newBBox, 1, 0)
                    if (existing.isEmpty() && newBBox != Constants.WORLD_BBOX) {
                        refreshChangesets()
                    }
                }
            }
        }
        viewModelScope.launch {
            connectivityObserver.isOnline.collect { online ->
                _uiState.value = _uiState.value.copy(isOnline = online)
            }
        }
    }

    fun loadMoreFromNetwork() {
        if (_uiState.value.isLoading || _uiState.value.isPaging) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPaging = true)

            // Find the oldest changeset date to use as closed_before
            val oldest = _uiState.value.changesets.minByOrNull { it.entity.createdAt }
            val closedBefore = oldest?.entity?.createdAt

            val timeRange = if (closedBefore != null) "2005-01-01T00:00:00Z,$closedBefore" else null

            val isUserFilterActive =
                _uiState.value.userFilter.isNotEmpty() || _uiState.value.uidFilter > 0L

            if (isUserFilterActive) {
                val bboxParam =
                    if (_uiState.value.includeOutsideBBox) null else _uiState.value.selectedBBox
                val userIdParam =
                    if (_uiState.value.uidFilter > 0L) _uiState.value.uidFilter else null
                val usernameParam =
                    if (_uiState.value.userFilter.isNotEmpty()) _uiState.value.userFilter else null

                val result = osmRepository.fetchUserChangesets(
                    userId = userIdParam,
                    bbox = bboxParam,
                    username = usernameParam,
                    timeRange = timeRange,
                    limit = 100
                )

                if (result is Result.Success) {
                    val list = result.data
                    if (list.isNotEmpty()) {
                        val bbox = _uiState.value.selectedBBox
                        val matching =
                            if (bboxParam == null) list else list.filter { it.intersectsBBox(bbox) }
                        changesetDao.insertOrUpdateChangesets(matching.map { it.toEntity(bbox) })
                        loadLocalChangesets(reset = true)
                    } else {
                        _uiState.value = _uiState.value.copy(isPaging = false, hasReachedEnd = true)
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        isPaging = false,
                        errorMessage = "Error fetching user changesets"
                    )
                }
            } else {
                val result = osmRepository.fetchRecentChangesets(
                    bbox = _uiState.value.selectedBBox,
                    timeRange = timeRange,
                    limit = 100
                )

                if (result is Result.Success) {
                    val list = result.data
                    if (list.isNotEmpty()) {
                        val bbox = _uiState.value.selectedBBox
                        val matching = list.filter { it.intersectsBBox(bbox) }
                        changesetDao.insertOrUpdateChangesets(matching.map { it.toEntity(bbox) })
                        loadLocalChangesets(reset = true)
                    } else {
                        _uiState.value = _uiState.value.copy(isPaging = false, hasReachedEnd = true)
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        isPaging = false,
                        errorMessage = "Error fetching recent changesets"
                    )
                }
            }
        }
    }

    fun loadLocalChangesets(reset: Boolean = false, syncDiffs: Boolean = false) {
        if (reset) {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                hasReachedEnd = false,
                dbOffset = 0,
                errorMessage = null
            )
        } else {
            val isBlocked = _uiState.value.isPaging || _uiState.value.isLoading
            if (isBlocked) return
            _uiState.value = _uiState.value.copy(isPaging = true, errorMessage = null)
        }

        viewModelScope.launch {
            val bbox = _uiState.value.selectedBBox
            val term = _uiState.value.searchTerm
            val userFilter = _uiState.value.userFilter
            val uidFilter = _uiState.value.uidFilter
            val reviewReq = _uiState.value.filterReviewRequested
            val anomalies = _uiState.value.filterAnomalies
            val onlyOpen = _uiState.value.filterOnlyOpen
            val hasComments = _uiState.value.filterHasComments
            val reviewModeInt = when (_uiState.value.osmchaReviewFilter) {
                OsmchaReviewFilterOption.ALL -> 0
                OsmchaReviewFilterOption.UNREVIEWED -> 1
                OsmchaReviewFilterOption.REVIEWED_ANY -> 2
                OsmchaReviewFilterOption.REVIEWED_GOOD -> 3
                OsmchaReviewFilterOption.REVIEWED_HARMFUL -> 4
            }
            val isUserFilterActive = userFilter.isNotEmpty() || uidFilter > 0L
            val includeOutside = isUserFilterActive && _uiState.value.includeOutsideBBox
            val selectedEditors = _uiState.value.selectedEditors.map { it.lowercase() }

            var currentOffset = if (reset) 0 else _uiState.value.dbOffset
            var dbEntities: List<ChangesetEntity>
            var entities: List<ChangesetEntity>
            var hasReachedEnd = false

            do {
                dbEntities = changesetDao.getChangesetsForBBoxFiltered(
                    bbox = bbox,
                    ignoreBBox = includeOutside,
                    userFilter = userFilter,
                    uidFilter = uidFilter,
                    searchTerm = term,
                    filterReviewRequested = reviewReq,
                    filterAnomalies = anomalies,
                    filterOnlyOpen = onlyOpen,
                    filterHasComments = hasComments,
                    filterOsmchaReviewMode = reviewModeInt,
                    limit = PAGE_SIZE,
                    offset = currentOffset
                )

                entities = dbEntities.let { list ->
                    val bboxFiltered = if (includeOutside) {
                        list
                    } else {
                        list.filter { it.intersectsBBox(bbox) }
                    }
                    bboxFiltered.filter { entity ->
                        val tags = entity.tagsJson?.lowercase() ?: ""
                        if (selectedEditors.isNotEmpty() &&
                            selectedEditors.none { tags.contains(it) }
                        ) {
                            return@filter false
                        }
                        true
                    }
                }

                currentOffset += dbEntities.size
                hasReachedEnd = dbEntities.size < PAGE_SIZE
            } while (entities.isEmpty() && !hasReachedEnd)

            val newUiModels = entities.map { it.toUiModel(_uiState.value.isOnline) }
            val currentList = if (reset) emptyList() else _uiState.value.changesets

            val updatedList = (currentList + newUiModels).distinctBy { it.entity.id }

            _uiState.value = _uiState.value.copy(
                changesets = updatedList,
                isLoading = false,
                isPaging = false,
                hasReachedEnd = hasReachedEnd,
                dbOffset = currentOffset
            )

            if (reset && syncDiffs) {
                syncFirst10ChangesetDiffs(entities)
            }
        }
    }

    /**
     * Called when the changeset list becomes visible: enriches the newest changesets
     * with diff details. The first page is loaded if the list is still empty.
     */
    fun onChangesetListOpened() {
        val entities = _uiState.value.changesets.map { it.entity }
        if (entities.isEmpty()) {
            loadLocalChangesets(reset = true, syncDiffs = true)
            return
        }
        syncFirst10ChangesetDiffs(entities)
        // The user list can append history changesets while this screen is not composed.
        if (_uiState.value.hasReachedEnd) loadLocalChangesets()
    }

    private fun syncFirst10ChangesetDiffs(entities: List<ChangesetEntity>) {
        val now = System.currentTimeMillis()
        val toRefresh = entities.take(10).filter { entity ->
            entity.numChanges > 0 &&
                (
                    !entity.isOsmchaChecked ||
                        (entity.open && now - entity.lastUpdated > DIFF_SYNC_MIN_INTERVAL_MS)
                    )
        }

        Timber.d(
            "syncFirst10ChangesetDiffs: found %d changesets to refresh in top 10 " +
                "(out of %d total entities)",
            toRefresh.size,
            entities.size
        )

        if (toRefresh.isEmpty()) {
            return
        }

        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            if (!settings.fetchChangesetDiffs) {
                Timber.d(
                    "syncFirst10ChangesetDiffs skipped: fetchChangesetDiffs is disabled in settings"
                )
                return@launch
            }

            val useOsmcha = settings.fetchChangesetDetailsFromOsmcha

            for (entity in toRefresh) {
                var updated = false
                if (useOsmcha) {
                    val result = osmChaRepository.getChangesetDetail(entity.id)
                    if (result is Result.Success) {
                        val detail = result.data
                        val props = detail.properties
                        val c = props.create
                        val m = props.modify
                        val d = props.delete
                        val reasonsAndTags =
                            (props.reasons.map { it.name } + props.tags.map { it.name })
                                .filter {
                                    !it.equals(
                                        "New mapper",
                                        ignoreCase = true
                                    ) &&
                                        !it.contains("user block", ignoreCase = true)
                                }
                                .distinct()
                        val reasonsJson = if (reasonsAndTags.isNotEmpty()) {
                            Json.encodeToString(reasonsAndTags)
                        } else {
                            null
                        }
                        val isSuspect =
                            props.harmful == true ||
                                (
                                    props.harmful != false &&
                                        reasonsAndTags.any {
                                            isSuspectReason(it)
                                        }
                                    )

                        Timber.d(
                            "OSMCha changeset %d detail: creates=%d, modifies=%d, " +
                                "deletes=%d, isSuspect=%b, checkUser=%s, tags/reasons=%s",
                            entity.id,
                            c,
                            m,
                            d,
                            isSuspect,
                            props.checkUser,
                            reasonsAndTags
                        )

                        changesetDao.updateOsmchaDetails(
                            changesetId = entity.id,
                            score = if (isSuspect || props.harmful == true) -1 else 0,
                            isSuspect = isSuspect,
                            harmful = props.harmful,
                            reasonsJson = reasonsJson,
                            checkUser = props.checkUser,
                            createCount = c,
                            modifyCount = m,
                            deleteCount = d
                        )
                        updateChangesetInStateFromDb(entity.id)
                        updated = true
                    } else {
                        Timber.w(
                            "OSMCha detail fetch failed for changeset %d: %s",
                            entity.id,
                            result.exceptionOrNull()?.message
                        )
                    }
                }

                // If OSMCha disabled or fails (e.g. 404), fallback to
                // gentle .osc download with delay
                if (!updated) {
                    kotlinx.coroutines.delay(200)
                    val oscResult = osmRepository.fetchChangesetDownload(entity.id)
                    if (!oscResult.isError) {
                        val group = oscResult.getOrNull()
                        if (group != null) {
                            val c = group.creates.size
                            val m = group.modifies.size
                            val d = group.deletes.size
                            Timber.d(
                                "OSM API .osc download for changeset %d: " +
                                    "creates=%d, modifies=%d, deletes=%d",
                                entity.id,
                                c,
                                m,
                                d
                            )
                            changesetDao.updateDiffCounts(entity.id, c, m, d)
                            updateChangesetInStateFromDb(entity.id)
                        }
                    } else {
                        Timber.w(
                            "OSM API .osc download failed for changeset %d: %s",
                            entity.id,
                            oscResult.exceptionOrNull()?.message
                        )
                    }
                }
            }
        }
    }

    private suspend fun updateChangesetInStateFromDb(changesetId: Long) {
        val updatedEntity = changesetDao.getChangesetById(changesetId)
        if (updatedEntity != null) {
            val isOnline = _uiState.value.isOnline
            val updatedList = _uiState.value.changesets.map {
                if (it.entity.id == changesetId) updatedEntity.toUiModel(isOnline) else it
            }
            _uiState.value = _uiState.value.copy(changesets = updatedList)
        }
    }

    fun refreshChangesets() {
        viewModelScope.launch {
            val showIndicator = _uiState.value.changesets.isNotEmpty()
            _uiState.value = _uiState.value.copy(
                isLoading = !showIndicator,
                isRefreshing = showIndicator
            )
            val bbox = _uiState.value.selectedBBox
            syncManager.executePhaseA(bbox, force = true)
            syncManager.executePhaseB(bbox = bbox)

            loadLocalChangesets(reset = true, syncDiffs = true)
            _uiState.value = _uiState.value.copy(isLoading = false, isRefreshing = false)
        }
    }

    fun updateSearchTerm(term: String) {
        val currentUidFilter = if (term.startsWith("uid:", ignoreCase = true) ||
            term.startsWith(
                "idu:",
                ignoreCase = true
            )
        ) {
            _uiState.value.uidFilter
        } else {
            0L
        }
        val isUserFilterActive = _uiState.value.userFilter.isNotEmpty() || currentUidFilter > 0L
        _uiState.value = _uiState.value.copy(
            searchTerm = term,
            uidFilter = currentUidFilter,
            includeOutsideBBox = isUserFilterActive && _uiState.value.includeOutsideBBox
        )
        loadLocalChangesets(true)
    }

    fun fetchUserChangesetsByUid(uid: Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearchingById = true)
            val bbox = _uiState.value.selectedBBox
            val isUserFilterActive = _uiState.value.userFilter.isNotEmpty() || uid > 0L
            val bboxParam =
                if (_uiState.value.includeOutsideBBox && isUserFilterActive) null else bbox
            val result =
                osmRepository.fetchUserChangesets(userId = uid, bbox = bboxParam, limit = 100)
            if (result is Result.Success) {
                val matching = if (bboxParam == null) {
                    result.data
                } else {
                    result.data.filter {
                        it.intersectsBBox(bbox)
                    }
                }
                val entities = matching.map { it.toEntity(bbox) }
                changesetDao.insertOrUpdateChangesets(entities)
                _uiState.value = _uiState.value.copy(
                    uidFilter = uid,
                    isSearchingById = false,
                    includeOutsideBBox = isUserFilterActive && _uiState.value.includeOutsideBBox
                )
                loadLocalChangesets(reset = true)
            } else {
                _uiState.value = _uiState.value.copy(isSearchingById = false)
            }
        }
    }

    fun updateUserFilter(username: String?) {
        val newUsername = username ?: ""
        val isUserFilterActive = newUsername.isNotEmpty() || _uiState.value.uidFilter > 0L
        _uiState.value = _uiState.value.copy(
            userFilter = newUsername,
            includeOutsideBBox = isUserFilterActive && _uiState.value.includeOutsideBBox
        )
        loadLocalChangesets(true)
    }

    fun clearUidFilter() {
        val isUserFilterActive = _uiState.value.userFilter.isNotEmpty()
        _uiState.value = _uiState.value.copy(
            uidFilter = 0L,
            includeOutsideBBox = isUserFilterActive && _uiState.value.includeOutsideBBox
        )
        loadLocalChangesets(true)
    }

    fun toggleIncludeOutsideBBox() {
        val isUserFilterActive =
            _uiState.value.userFilter.isNotEmpty() || _uiState.value.uidFilter > 0L
        if (!isUserFilterActive) return
        _uiState.value =
            _uiState.value.copy(includeOutsideBBox = !_uiState.value.includeOutsideBBox)
        loadLocalChangesets(true)
    }

    fun toggleFilterReviewRequested() {
        _uiState.value =
            _uiState.value.copy(filterReviewRequested = !_uiState.value.filterReviewRequested)
        loadLocalChangesets(true)
    }

    fun toggleFilterAnomalies() {
        _uiState.value =
            _uiState.value.copy(filterAnomalies = !_uiState.value.filterAnomalies)
        loadLocalChangesets(true)
    }

    fun toggleFilterOnlyOpen() {
        _uiState.value =
            _uiState.value.copy(filterOnlyOpen = !_uiState.value.filterOnlyOpen)
        loadLocalChangesets(true)
    }

    fun toggleFilterHasComments() {
        _uiState.value =
            _uiState.value.copy(filterHasComments = !_uiState.value.filterHasComments)
        loadLocalChangesets(true)
    }

    fun updateSelectedEditors(editors: Set<String>) {
        _uiState.value = _uiState.value.copy(selectedEditors = editors)
        loadLocalChangesets(true)
    }

    fun updateOsmchaReviewFilter(option: OsmchaReviewFilterOption) {
        _uiState.value = _uiState.value.copy(osmchaReviewFilter = option)
        loadLocalChangesets(true)
    }

    fun updateAdvancedFilters(state: AdvancedFiltersState) {
        _uiState.value = _uiState.value.copy(
            filterReviewRequested = state.filterReviewRequested,
            filterOnlyOpen = state.filterOnlyOpen,
            filterHasComments = state.filterHasComments,
            filterAnomalies = state.filterAnomalies,
            osmchaReviewFilter = state.osmchaReviewFilter
        )
        loadLocalChangesets(true)
    }

    fun searchChangesetById(id: Long, onResult: (Long?) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearchingById = true)

            // 1. Check local DB first
            val local = changesetDao.getChangesetById(id)
            if (local != null) {
                _uiState.value = _uiState.value.copy(isSearchingById = false)
                onResult(id)
                return@launch
            }

            // 2. If not in DB, fetch from API
            val result = osmRepository.fetchChangesetById(id)
            if (result is Result.Success) {
                val bbox = _uiState.value.selectedBBox
                val entity = result.data.toEntity(bbox)
                changesetDao.insertOrUpdateChangesets(listOf(entity))
                loadLocalChangesets(reset = true)
                _uiState.value = _uiState.value.copy(isSearchingById = false)
                onResult(id)
            } else {
                _uiState.value = _uiState.value.copy(isSearchingById = false)
                onResult(null)
            }
        }
    }

    fun loadChangesetElements(changesetId: Long) {
        viewModelScope.launch {
            loadChangesetElementsInternal(changesetId)
        }
    }

    private suspend fun loadChangesetElementsInternal(changesetId: Long) {
        _uiState.value =
            _uiState.value.copy(isElementsLoading = true, selectedChangesetElements = null)
        val result = osmRepository.fetchChangesetDownload(changesetId)
        if (!result.isError) {
            val group = result.getOrNull()
            _uiState.value = _uiState.value.copy(selectedChangesetElements = group)
            if (group != null) {
                val c = group.creates.size
                val m = group.modifies.size
                val d = group.deletes.size
                changesetDao.updateDiffCounts(changesetId, c, m, d)
                updateChangesetInStateFromDb(changesetId)
            }
        }
        _uiState.value = _uiState.value.copy(isElementsLoading = false)
    }

    fun refreshOsmchaDetails(changesetId: Long, forceRefresh: Boolean = true) {
        viewModelScope.launch {
            refreshOsmchaDetailsInternal(changesetId, forceRefresh)
        }
    }

    private suspend fun refreshOsmchaDetailsInternal(changesetId: Long, forceRefresh: Boolean) {
        val result =
            osmChaRepository.getChangesetDetail(changesetId, forceRefresh = forceRefresh)
        val detail = result.getOrNull()
        if (detail != null) {
            val props = detail.properties
            val reasonsAndTags = (props.reasons.map { it.name } + props.tags.map { it.name })
                .filter {
                    !it.equals(
                        "New mapper",
                        ignoreCase = true
                    ) &&
                        !it.contains("user block", ignoreCase = true)
                }
                .distinct()
            val reasonsJson = if (reasonsAndTags.isNotEmpty()) {
                Json.encodeToString(reasonsAndTags)
            } else {
                null
            }

            val isSuspect =
                props.harmful == true ||
                    (
                        props.harmful != false &&
                            reasonsAndTags.any {
                                isSuspectReason(it)
                            }
                        )

            Timber.d(
                "OSMCha changeset %d refreshed: isSuspect=%b, checkUser=%s, tags/reasons=%s",
                changesetId,
                isSuspect,
                props.checkUser,
                reasonsAndTags
            )

            changesetDao.updateOsmchaDetails(
                changesetId = changesetId,
                score = if (isSuspect || props.harmful == true) -1 else 0,
                isSuspect = isSuspect,
                harmful = props.harmful,
                reasonsJson = reasonsJson,
                checkUser = props.checkUser,
                createCount = props.create,
                modifyCount = props.modify,
                deleteCount = props.delete
            )

            updateChangesetInStateFromDb(changesetId)
        } else {
            Timber.w(
                "OSMCha changeset %d detail request failed or empty",
                changesetId
            )
        }
    }

    /**
     * Full refresh of a single changeset: metadata (comment, bbox), OSMCha analysis and
     * diff elements. Used by pull-to-refresh on the detail screen.
     */
    fun refreshChangesetDetails(changesetId: Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDetailRefreshing = true)
            refreshChangesetMetadata(changesetId)

            val settings = settingsRepository.settingsFlow.first()
            if (settings.fetchChangesetDetailsFromOsmcha) {
                refreshOsmchaDetailsInternal(changesetId, forceRefresh = true)
            }
            // Diff elements are downloaded on demand by the detail screen (onExpandElements).

            _uiState.value = _uiState.value.copy(isDetailRefreshing = false)
        }
    }

    private suspend fun refreshChangesetMetadata(changesetId: Long) {
        val result = osmRepository.fetchChangesetById(changesetId)
        if (result is Result.Success) {
            val bbox = _uiState.value.selectedBBox
            changesetDao.insertOrUpdateChangesets(listOf(result.data.toEntity(bbox)))
            updateChangesetInStateFromDb(changesetId)
        }
    }

    private fun OsmChangeset.toEntity(bbox: String): ChangesetEntity {
        val tagsJson = if (!tags.isNullOrEmpty()) {
            Json.encodeToString(tags)
        } else {
            null
        }
        return ChangesetEntity(
            id = id,
            bbox = bbox,
            createdAt = createdAt,
            closedAt = closedAt,
            open = open,
            user = user,
            uid = uid,
            minLat = minLat,
            minLon = minLon,
            maxLat = maxLat,
            maxLon = maxLon,
            numChanges = totalChanges,
            commentsCount = commentsCount,
            tagsJson = tagsJson,
            etag = null,
            lastModified = null
        )
    }

    private fun ChangesetEntity.toUiModel(isOnline: Boolean): ChangesetUiModel {
        val reasonsList = try {
            if (!osmchaReasonsJson.isNullOrBlank()) {
                Json.decodeFromString<List<String>>(osmchaReasonsJson)
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
        return ChangesetUiModel(
            entity = this,
            reasons = reasonsList,
            isOnline = isOnline
        )
    }
}
