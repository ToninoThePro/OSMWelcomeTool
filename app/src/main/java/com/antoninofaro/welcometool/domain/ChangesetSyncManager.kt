package com.antoninofaro.welcometool.domain

import com.antoninofaro.welcometool.data.entity.AreaSyncStateEntity
import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.local.dao.AreaSyncStateDao
import com.antoninofaro.welcometool.data.local.dao.ChangesetDao
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.repository.OsmRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.data.network.interceptor.RateLimitException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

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
     * Executes Phase A sync: fetches new changesets for the specified area [bbox]
     * using backward cursor pagination without gaps.
     *
     * A sync that completed less than [MIN_SYNC_INTERVAL_MS] ago is skipped unless [force] is set,
     * so the UI and the background worker do not duplicate the same request.
     */
    suspend fun executePhaseA(
        bbox: String,
        syncStartTimeMs: Long = System.currentTimeMillis(),
        initialWindowHours: Long = 24L,
        maxPages: Int = MAX_PHASE_A_PAGES,
        delayBetweenPagesMs: Long = INTER_PAGE_DELAY_MS,
        force: Boolean = false
    ): Result<List<OsmChangeset>> {
        var syncState = areaSyncStateDao.getSyncState(bbox)
            ?: AreaSyncStateEntity(bbox)
        val lastSyncMs = syncState.lastSyncStartTimeMs

        if (!force && lastSyncMs > 0L) {
            val elapsedSinceLastSync = syncStartTimeMs - lastSyncMs
            if (elapsedSinceLastSync in 0 until MIN_SYNC_INTERVAL_MS) {
                Timber.d(
                    "Phase A skipped for bbox %s: last sync %d min ago",
                    bbox,
                    elapsedSinceLastSync / 60_000L
                )
                return Result.Success(emptyList())
            }
        }

        val cursorStartInstant = if (lastSyncMs > 0L) {
            Instant.ofEpochMilli(lastSyncMs)
        } else {
            Instant.ofEpochMilli(syncStartTimeMs).minus(initialWindowHours, ChronoUnit.HOURS)
        }

        val t1Instant = cursorStartInstant.minus(5, ChronoUnit.MINUTES)
        val t1Str = t1Instant.toString()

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

            val timeParam = if (currentT2Str == null) t1Str else "$t1Str,$currentT2Str"
            val pageResult = osmRepository.fetchRecentChangesets(
                bbox = bbox,
                timeRange = timeParam,
                limit = PAGE_LIMIT
            )

            if (pageResult !is Result.Success) {
                allPagesSuccessful = false
                val exception = pageResult.exceptionOrNull()
                if (exception is RateLimitException) {
                    throw exception
                }
                Timber.w("Phase A sync page %d failed: %s", pageCount, exception?.message)
                break
            }

            val pageList = pageResult.data
            if (pageList.isEmpty()) {
                break
            }

            val newItems = pageList.filter { seenIds.add(it.id) }
            if (newItems.isEmpty()) {
                Timber.d("Phase A anti-loop triggered at page %d (no new IDs)", pageCount)
                break
            }

            // Early exit if we encounter changesets already synced in previous Phase A runs
            if (syncState.forwardCursorId > 0L) {
                val trulyNewItems = newItems.filter { it.id > syncState.forwardCursorId }
                allFetched.addAll(trulyNewItems)
                if (newItems.any { it.id <= syncState.forwardCursorId }) {
                    Timber.d(
                        "Phase A early exit triggered at page %d " +
                            "(reached previously synced changeset ID %d)",
                        pageCount,
                        syncState.forwardCursorId
                    )
                    break
                }
            } else {
                allFetched.addAll(newItems)
            }

            if (pageList.size < PAGE_LIMIT) {
                break
            }

            val oldestInPage = pageList.minByOrNull { parseInstantToEpochMilli(it.createdAt) }
            if (oldestInPage == null) break

            val oldestInstant =
                Instant.ofEpochMilli(parseInstantToEpochMilli(oldestInPage.createdAt))
            currentT2Str = oldestInstant.plus(1, ChronoUnit.SECONDS).toString()
        }

        if (pageCount >= maxPages) {
            Timber.w(
                "Reached max limit of %d pages during Phase A sync for bbox %s",
                maxPages,
                bbox
            )
        }

        if (allFetched.isNotEmpty()) {
            val entities = allFetched.map { it.toEntity(bbox, "recent") }
            changesetDao.insertOrUpdateChangesets(entities)
        }

        if (allPagesSuccessful) {
            syncState = syncState.copy(lastSyncStartTimeMs = syncStartTimeMs)
            val maxChangeset = allFetched.maxByOrNull { it.id }
            if (maxChangeset != null && maxChangeset.id > syncState.forwardCursorId) {
                syncState = syncState.copy(
                    forwardCursorId = maxChangeset.id,
                    forwardCursorDate = maxChangeset.createdAt
                )
            }
            areaSyncStateDao.insertOrUpdate(syncState)

            // Legacy fallbacks (optional but safe)
            settingsRepository.updateLastSyncStartTimeMs(syncStartTimeMs)
            allFetched.maxByOrNull { it.createdAt }?.let { newest ->
                settingsRepository.updateLastKnownChangesetId(newest.id)
                settingsRepository.updateLastKnownChangesetDate(newest.createdAt)
            }
        }

        return Result.Success(allFetched)
    }

    /**
     * Executes Phase B sync: updates status for changesets that are currently open in Room.
     * Only runs if open changesets exist and enough time has elapsed since last Phase B run.
     * Changesets younger than [PHASE_B_FAST_AGE_HOURS] are polled every run, older ones only
     * every [PHASE_B_SLOW_CADENCE_MS]. Tracking stops at [MAX_TRACKING_AGE_HOURS] because OSM
     * auto-closes changesets after 24 hours of inactivity.
     */
    suspend fun executePhaseB(
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false,
        bbox: String
    ): Int {
        var syncState = areaSyncStateDao.getSyncState(bbox)
            ?: AreaSyncStateEntity(bbox)
        val lastPhaseB = syncState.lastPhaseBTimeMs

        if (!force && (nowMs - lastPhaseB) < PHASE_B_CADENCE_MS) {
            Timber.d("Phase B skipped due to cadence interval (%d ms elapsed)", nowMs - lastPhaseB)
            return 0
        }

        val openEntities = changesetDao.getOpenChangesetsForTracking()
        if (openEntities.isEmpty()) {
            syncState = syncState.copy(lastPhaseBTimeMs = nowMs)
            areaSyncStateDao.insertOrUpdate(syncState)
            return 0
        }

        var updatedCount = 0

        val (expired, active) = openEntities.partition {
            ageHours(it.createdAt, nowMs) >= MAX_TRACKING_AGE_HOURS
        }

        // One last fetch before tracking stops, so an expired changeset is not frozen as "open"
        // with stale counts (OSM closes it 24h after the last edit, not after creation).
        val expiredFetched = mutableMapOf<Long, OsmChangeset>()
        expired.chunked(PAGE_LIMIT).forEach { chunk ->
            val result = osmRepository.fetchChangesetsByIds(chunk.map { it.id })
            if (result is Result.Success) result.data.forEach { expiredFetched[it.id] = it }
        }
        expired.forEach { entity ->
            val fetched = expiredFetched[entity.id]
            changesetDao.updatePhaseBStatus(
                changesetId = entity.id,
                open = fetched?.open ?: entity.open,
                closedAt = fetched?.closedAt ?: entity.closedAt,
                numChanges = fetched?.totalChanges ?: entity.numChanges,
                commentsCount = fetched?.commentsCount ?: entity.commentsCount,
                stopTracking = true,
                tagsJson = fetched?.tags?.let { json.encodeToString(it) } ?: entity.tagsJson,
                minLat = fetched?.minLat ?: entity.minLat,
                minLon = fetched?.minLon ?: entity.minLon,
                maxLat = fetched?.maxLat ?: entity.maxLat,
                maxLon = fetched?.maxLon ?: entity.maxLon,
                lastUpdated = nowMs
            )
            updatedCount++
        }

        val dueEntities = active.filter { entity ->
            force || ageHours(entity.createdAt, nowMs) < PHASE_B_FAST_AGE_HOURS ||
                (nowMs - entity.lastUpdated) >= PHASE_B_SLOW_CADENCE_MS
        }

        dueEntities.chunked(PAGE_LIMIT).forEach { chunk ->
            val result = osmRepository.fetchChangesetsByIds(chunk.map { it.id })

            if (result is Result.Success) {
                val fetchedMap = result.data.associateBy { it.id }

                for (entity in chunk) {
                    val fetched = fetchedMap[entity.id] ?: continue
                    changesetDao.updatePhaseBStatus(
                        changesetId = entity.id,
                        open = fetched.open,
                        closedAt = fetched.closedAt,
                        numChanges = fetched.totalChanges,
                        commentsCount = fetched.commentsCount,
                        stopTracking = !fetched.open,
                        tagsJson = fetched.tags?.let { json.encodeToString(it) }
                            ?: entity.tagsJson,
                        minLat = fetched.minLat ?: entity.minLat,
                        minLon = fetched.minLon ?: entity.minLon,
                        maxLat = fetched.maxLat ?: entity.maxLat,
                        maxLon = fetched.maxLon ?: entity.maxLon,
                        lastUpdated = nowMs
                    )
                    updatedCount++
                }
            }
        }

        syncState = syncState.copy(lastPhaseBTimeMs = nowMs)
        areaSyncStateDao.insertOrUpdate(syncState)
        return updatedCount
    }

    private fun ageHours(createdAt: String, nowMs: Long): Long {
        return (nowMs - parseInstantToEpochMilli(createdAt)) / 3_600_000L
    }

    private fun OsmChangeset.toEntity(
        bbox: String,
        fetchSource: String = "unknown"
    ): ChangesetEntity {
        val tagsJsonStr = if (!tags.isNullOrEmpty()) {
            json.encodeToString(tags)
        } else null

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

    private fun parseInstantToEpochMilli(isoString: String): Long {
        return try {
            Instant.parse(isoString).toEpochMilli()
        } catch (_: Exception) {
            0L
        }
    }
}
