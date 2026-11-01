package com.antoninofaro.welcometool.domain

import com.antoninofaro.welcometool.data.entity.AreaSyncStateEntity
import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.local.dao.AreaSyncStateDao
import com.antoninofaro.welcometool.data.local.dao.ChangesetDao
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.network.interceptor.RateLimitException
import com.antoninofaro.welcometool.data.repository.OsmRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.domain.ChangesetSyncManager.Companion.PHASE_B_FAST_AGE_HOURS
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import timber.log.Timber

@Singleton
class ChangesetSyncManager @Inject constructor(
    private val osmRepository: OsmRepository,
    private val changesetDao: ChangesetDao,
    private val areaSyncStateDao: AreaSyncStateDao,
    private val settingsRepository: SettingsRepository,
    private val json: Json
) {
    companion object {
        const val PAGE_LIMIT = 100
        const val MAX_PHASE_A_PAGES = 10
        const val PHASE_B_CADENCE_MS = 30 * 60 * 1000L // 30 minutes
        const val PHASE_B_SLOW_CADENCE_MS = 4 * 60 * 60 * 1000L // 4 hours
        private const val PHASE_B_FAST_AGE_HOURS = 2L
        const val MAX_TRACKING_AGE_HOURS = 24L
        const val INTER_PAGE_DELAY_MS = 1000L
        const val MIN_SYNC_INTERVAL_MS = 10 * 60 * 1000L // 10 minutes
    }

    /**
     * Executes Phase A sync: fetches new changesets for the specified
     * area [bbox] using backward cursor pagination without gaps.
     *
     * A sync that completed less than [MIN_SYNC_INTERVAL_MS] ago is
     * skipped unless [force] is set, so the UI and the background
     * worker do not duplicate the same request.
     */
    suspend fun executePhaseA(
        bbox: String,
        syncStartTimeMs: Long = System.currentTimeMillis(),
        initialWindowHours: Long = 24L,
        maxPages: Int = MAX_PHASE_A_PAGES,
        delayBetweenPagesMs: Long = INTER_PAGE_DELAY_MS,
        force: Boolean = false
    ): Result<List<OsmChangeset>> {
        val syncState = areaSyncStateDao.getSyncState(bbox)
            ?: AreaSyncStateEntity(bbox)

        if (shouldSkipPhaseA(syncState, syncStartTimeMs, force)) {
            return Result.Success(emptyList())
        }

        val t1Str = computePhaseAStartTime(
            syncState, syncStartTimeMs, initialWindowHours
        )

        val (allFetched, allPagesSuccessful) = fetchPhaseAPages(
            bbox, t1Str, syncState, maxPages, delayBetweenPagesMs
        )

        persistPhaseAResults(allFetched, bbox)

        if (allPagesSuccessful) {
            updatePhaseASyncState(
                syncState, syncStartTimeMs, allFetched
            )
        }

        return Result.Success(allFetched)
    }

    private fun shouldSkipPhaseA(
        syncState: AreaSyncStateEntity,
        syncStartTimeMs: Long,
        force: Boolean
    ): Boolean {
        if (force) return false
        val lastSyncMs = syncState.lastSyncStartTimeMs
        if (lastSyncMs <= 0L) return false
        val elapsed = syncStartTimeMs - lastSyncMs
        if (elapsed in 0 until MIN_SYNC_INTERVAL_MS) {
            Timber.d(
                "Phase A skipped for bbox %s: last sync %d min ago",
                syncState.bbox,
                elapsed / 60_000L
            )
            return true
        }
        return false
    }

    private fun computePhaseAStartTime(
        syncState: AreaSyncStateEntity,
        syncStartTimeMs: Long,
        initialWindowHours: Long
    ): String {
        val lastSyncMs = syncState.lastSyncStartTimeMs
        val cursorStartInstant = if (lastSyncMs > 0L) {
            Instant.ofEpochMilli(lastSyncMs)
        } else {
            Instant.ofEpochMilli(syncStartTimeMs)
                .minus(initialWindowHours, ChronoUnit.HOURS)
        }
        return cursorStartInstant
            .minus(5, ChronoUnit.MINUTES)
            .toString()
    }

    private suspend fun fetchPhaseAPages(
        bbox: String,
        t1Str: String,
        syncState: AreaSyncStateEntity,
        maxPages: Int,
        delayBetweenPagesMs: Long
    ): Pair<List<OsmChangeset>, Boolean> {
        val allFetched = mutableListOf<OsmChangeset>()
        val seenIds = mutableSetOf<Long>()
        var currentT2Str: String? = null
        var pageCount = 0
        var allPagesSuccessful = true

        while (pageCount < maxPages) {
            pageCount++
            if (pageCount > 1 && delayBetweenPagesMs > 0) {
                delay(delayBetweenPagesMs)
            }

            val timeParam = buildTimeParam(t1Str, currentT2Str)
            val pageResult = osmRepository.fetchRecentChangesets(
                bbox = bbox, timeRange = timeParam, limit = PAGE_LIMIT
            )

            if (pageResult !is Result.Success) {
                allPagesSuccessful = false
                handlePageError(pageResult, pageCount)
                break
            }

            val hasMore = processPageChangesets(
                pageResult.data, seenIds, syncState, allFetched, pageCount
            )
            if (!hasMore) break

            currentT2Str = advanceCursor(pageResult.data) ?: break
        }

        if (pageCount >= maxPages) {
            Timber.w(
                "Reached max limit of %d pages during Phase A for bbox %s",
                maxPages, bbox
            )
        }

        return allFetched to allPagesSuccessful
    }

    /**
     * Deduplicates and collects items from a page.
     * Returns true if pagination should continue, false to stop.
     */
    private fun processPageChangesets(
        pageList: List<OsmChangeset>,
        seenIds: MutableSet<Long>,
        syncState: AreaSyncStateEntity,
        allFetched: MutableList<OsmChangeset>,
        pageCount: Int
    ): Boolean {
        if (pageList.isEmpty()) return false

        val newItems = pageList.filter { seenIds.add(it.id) }
        if (newItems.isEmpty()) {
            Timber.d(
                "Phase A anti-loop triggered at page %d (no new IDs)",
                pageCount
            )
            return false
        }

        val shouldStop = collectNewItems(
            newItems, syncState, allFetched, pageCount
        )
        return !shouldStop && pageList.size >= PAGE_LIMIT
    }

    private fun buildTimeParam(t1Str: String, currentT2Str: String?): String = if (currentT2Str == null) t1Str else "$t1Str,$currentT2Str"

    private fun handlePageError(pageResult: Result<*>, pageCount: Int) {
        val exception = pageResult.exceptionOrNull()
        if (exception is RateLimitException) throw exception
        Timber.w(
            "Phase A sync page %d failed: %s",
            pageCount, exception?.message
        )
    }

    /**
     * Adds truly-new items to [allFetched] and returns `true`
     * when pagination should stop (we reached a previously
     * synced changeset).
     */
    private fun collectNewItems(
        newItems: List<OsmChangeset>,
        syncState: AreaSyncStateEntity,
        allFetched: MutableList<OsmChangeset>,
        pageCount: Int
    ): Boolean {
        if (syncState.forwardCursorId > 0L) {
            allFetched.addAll(
                newItems.filter { it.id > syncState.forwardCursorId }
            )
            if (newItems.any { it.id <= syncState.forwardCursorId }) {
                Timber.d(
                    "Phase A early exit triggered at page %d " +
                        "(reached previously synced ID %d)",
                    pageCount, syncState.forwardCursorId
                )
                return true
            }
        } else {
            allFetched.addAll(newItems)
        }
        return false
    }

    private fun advanceCursor(pageList: List<OsmChangeset>): String? {
        val oldest = pageList.minByOrNull {
            parseInstantToEpochMilli(it.createdAt)
        } ?: return null
        val oldestInstant = Instant.ofEpochMilli(
            parseInstantToEpochMilli(oldest.createdAt)
        )
        return oldestInstant.plus(1, ChronoUnit.SECONDS).toString()
    }

    private suspend fun persistPhaseAResults(fetched: List<OsmChangeset>, bbox: String) {
        if (fetched.isNotEmpty()) {
            val entities = fetched.map { it.toEntity(bbox, "recent") }
            changesetDao.insertOrUpdateChangesets(entities)
        }
    }

    private suspend fun updatePhaseASyncState(
        syncState: AreaSyncStateEntity,
        syncStartTimeMs: Long,
        allFetched: List<OsmChangeset>
    ) {
        var updated = syncState.copy(
            lastSyncStartTimeMs = syncStartTimeMs
        )
        val maxChangeset = allFetched.maxByOrNull { it.id }
        if (maxChangeset != null &&
            maxChangeset.id > updated.forwardCursorId
        ) {
            updated = updated.copy(
                forwardCursorId = maxChangeset.id,
                forwardCursorDate = maxChangeset.createdAt
            )
        }
        areaSyncStateDao.insertOrUpdate(updated)

        // Legacy fallbacks (optional but safe)
        settingsRepository.updateLastSyncStartTimeMs(syncStartTimeMs)
        allFetched.maxByOrNull { it.createdAt }?.let { newest ->
            settingsRepository.updateLastKnownChangesetId(newest.id)
            settingsRepository.updateLastKnownChangesetDate(newest.createdAt)
        }
    }

    // ─── Phase B ───────────────────────────────────────────────

    /**
     * Executes Phase B sync: updates status for changesets that are
     * currently open in Room. Only runs if open changesets exist and
     * enough time has elapsed since the last Phase B run.
     * Changesets younger than [PHASE_B_FAST_AGE_HOURS] are polled
     * every run, older ones only every [PHASE_B_SLOW_CADENCE_MS].
     * Tracking stops at [MAX_TRACKING_AGE_HOURS] because OSM
     * auto-closes changesets after 24 hours of inactivity.
     */
    suspend fun executePhaseB(
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false,
        bbox: String
    ): Int {
        var syncState = areaSyncStateDao.getSyncState(bbox)
            ?: AreaSyncStateEntity(bbox)

        if (!force && (nowMs - syncState.lastPhaseBTimeMs) < PHASE_B_CADENCE_MS) {
            Timber.d(
                "Phase B skipped due to cadence interval (%d ms elapsed)",
                nowMs - syncState.lastPhaseBTimeMs
            )
            return 0
        }

        val openEntities = changesetDao.getOpenChangesetsForTracking()
        if (openEntities.isEmpty()) {
            syncState = syncState.copy(lastPhaseBTimeMs = nowMs)
            areaSyncStateDao.insertOrUpdate(syncState)
            return 0
        }

        val (expired, active) = openEntities.partition {
            ageHours(it.createdAt, nowMs) >= MAX_TRACKING_AGE_HOURS
        }

        var updatedCount = updateExpiredChangesets(expired, nowMs)
        updatedCount += updateActiveChangesets(active, nowMs, force)

        syncState = syncState.copy(lastPhaseBTimeMs = nowMs)
        areaSyncStateDao.insertOrUpdate(syncState)
        return updatedCount
    }

    private suspend fun updateExpiredChangesets(expired: List<ChangesetEntity>, nowMs: Long): Int {
        if (expired.isEmpty()) return 0

        val fetched = mutableMapOf<Long, OsmChangeset>()
        expired.chunked(PAGE_LIMIT).forEach { chunk ->
            val result = osmRepository.fetchChangesetsByIds(
                chunk.map { it.id }
            )
            if (result is Result.Success) {
                result.data.forEach { fetched[it.id] = it }
            }
        }

        expired.forEach { entity ->
            val remote = fetched[entity.id]
            updateChangesetFromRemote(entity, remote, nowMs, stopTracking = true)
        }
        return expired.size
    }

    private suspend fun updateActiveChangesets(
        active: List<ChangesetEntity>,
        nowMs: Long,
        force: Boolean
    ): Int {
        val dueEntities = active.filter { entity ->
            force ||
                ageHours(entity.createdAt, nowMs) < PHASE_B_FAST_AGE_HOURS ||
                (nowMs - entity.lastUpdated) >= PHASE_B_SLOW_CADENCE_MS
        }
        var updatedCount = 0

        dueEntities.chunked(PAGE_LIMIT).forEach { chunk ->
            val result = osmRepository.fetchChangesetsByIds(
                chunk.map { it.id }
            )
            if (result is Result.Success) {
                val fetchedMap = result.data.associateBy { it.id }
                for (entity in chunk) {
                    val remote = fetchedMap[entity.id] ?: continue
                    updateChangesetFromRemote(
                        entity, remote, nowMs,
                        stopTracking = !remote.open
                    )
                    updatedCount++
                }
            }
        }
        return updatedCount
    }

    private suspend fun updateChangesetFromRemote(
        entity: ChangesetEntity,
        remote: OsmChangeset?,
        nowMs: Long,
        stopTracking: Boolean
    ) {
        changesetDao.updatePhaseBStatus(
            changesetId = entity.id,
            open = remote?.open ?: entity.open,
            closedAt = remote?.closedAt ?: entity.closedAt,
            numChanges = remote?.totalChanges ?: entity.numChanges,
            commentsCount = remote?.commentsCount ?: entity.commentsCount,
            stopTracking = stopTracking,
            tagsJson = remote?.tags?.let { json.encodeToString(it) }
                ?: entity.tagsJson,
            minLat = remote?.minLat ?: entity.minLat,
            minLon = remote?.minLon ?: entity.minLon,
            maxLat = remote?.maxLat ?: entity.maxLat,
            maxLon = remote?.maxLon ?: entity.maxLon,
            lastUpdated = nowMs
        )
    }

    // ─── Utilities ─────────────────────────────────────────────

    private fun ageHours(createdAt: String, nowMs: Long): Long = (nowMs - parseInstantToEpochMilli(createdAt)) / 3_600_000L

    private fun OsmChangeset.toEntity(
        bbox: String,
        fetchSource: String = "unknown"
    ): ChangesetEntity {
        val tagsJsonStr = if (!tags.isNullOrEmpty()) {
            json.encodeToString(tags)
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
            tagsJson = tagsJsonStr,
            fetchSource = fetchSource,
            etag = etag,
            lastModified = lastModified
        )
    }

    private fun parseInstantToEpochMilli(isoString: String): Long = try {
        Instant.parse(isoString).toEpochMilli()
    } catch (_: Exception) {
        0L
    }
}
