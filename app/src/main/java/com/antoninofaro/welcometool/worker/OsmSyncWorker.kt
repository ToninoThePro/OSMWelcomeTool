package com.antoninofaro.welcometool.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.antoninofaro.welcometool.data.cache.CacheSizeCalculator
import com.antoninofaro.welcometool.data.entity.UserEntity
import com.antoninofaro.welcometool.data.local.dao.UserDao
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.data.model.Result as ApiResult
import com.antoninofaro.welcometool.data.network.interceptor.RateLimitException
import com.antoninofaro.welcometool.data.repository.AppSettings
import com.antoninofaro.welcometool.data.repository.NotifiedUserStorage
import com.antoninofaro.welcometool.data.repository.OsmRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.data.repository.WelcomedUserStorage
import com.antoninofaro.welcometool.domain.ChangesetSyncManager
import com.antoninofaro.welcometool.domain.UserAnalyzer
import com.antoninofaro.welcometool.utils.NetworkStats
import com.antoninofaro.welcometool.utils.NotificationHelper
import com.antoninofaro.welcometool.utils.WorkerUtils
import com.antoninofaro.welcometool.utils.toEntity
import com.antoninofaro.welcometool.utils.toOsmUser
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class OsmSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncManager: ChangesetSyncManager,
    private val osmRepository: OsmRepository,
    private val userDao: UserDao,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: NotificationHelper,
    private val notifiedUserStorage: NotifiedUserStorage,
    private val welcomedUserStorage: WelcomedUserStorage,
    private val cacheSizeCalculator: CacheSizeCalculator
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val USER_FETCH_BATCH_SIZE = 50 // OSM users.json accepts up to 100 ids
        private const val USER_CACHE_TTL_MS = 24 * 60 * 60 * 1000L
    }

    override suspend fun doWork(): Result {
        Timber.d("OsmSyncWorker started")

        return try {
            val settings = settingsRepository.settingsFlow.first()

            val elapsedSinceLastSync = System.currentTimeMillis() - settings.lastSyncStartTimeMs
            if (settings.lastSyncStartTimeMs > 0L &&
                elapsedSinceLastSync in 0 until ChangesetSyncManager.MIN_SYNC_INTERVAL_MS
            ) {
                Timber.d("Sync skipped: last sync %d min ago", elapsedSinceLastSync / 60_000L)
                return Result.success()
            }

            val syncResult = syncManager.executePhaseA(bbox = settings.defaultBBox)
            if (syncResult !is ApiResult.Success) {
                return Result.retry()
            }

            val allChangesets = syncResult.data

            syncManager.executePhaseB(bbox = settings.defaultBBox)

            try {
                cacheSizeCalculator.enforceRoomRetention()
            } catch (e: Exception) {
                // Retention is best-effort: never retry a whole sync because of it.
                Timber.w(e, "Room retention check failed")
            }

            // Mapper analysis runs first: it persists the newcomer flags used to filter changesets.
            checkNewMappers(allChangesets, settings)
            val hasNewChangesets = checkNewChangesets(allChangesets, settings)

            Timber.i("Scan metrics: changesets=%d result=success", allChangesets.size)

            if (hasNewChangesets) {
                WorkerUtils.scheduleOsmSyncWorker(
                    applicationContext,
                    settings.autoRefreshInterval,
                    settings.autoRefresh
                )
            } else {
                val slowInterval = 120 // 2 hours
                if (settings.autoRefreshInterval < slowInterval) {
                    Timber.d(
                        "No new changesets, applying dynamic backoff to %d minutes",
                        slowInterval
                    )
                    WorkerUtils.scheduleOsmSyncWorker(
                        applicationContext,
                        slowInterval,
                        settings.autoRefresh
                    )
                }
            }

            NetworkStats.log("OsmSyncWorker")
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: RateLimitException) {
            Timber.w(
                "RateLimitException in OsmSyncWorker, returning Result.retry(). Retry after: %ds",
                e.retryAfterSeconds
            )
            Result.retry()
        } catch (e: Exception) {
            Timber.e(e, "Error during OsmSyncWorker execution")
            Result.retry()
        }
    }

    private suspend fun checkNewChangesets(
        changesets: List<OsmChangeset>,
        settings: AppSettings
    ): Boolean {
        val lastKnownId = settings.lastKnownChangesetId
        val maxId = changesets.maxOfOrNull { it.id } ?: return false

        if (maxId > lastKnownId) {
            val newChangesets = changesets.filter { it.id > lastKnownId }
            Timber.d("New changesets found: ${newChangesets.size}")

            if (lastKnownId != 0L &&
                settings.showNewChangesetNotifications &&
                newChangesets.isNotEmpty()
            ) {
                val excludedEditors = settings.filterEditorQuery
                    .split(",")
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                val filteredChangesets = newChangesets.filter { cs ->
                    val tags = cs.tags?.toString()?.lowercase() ?: ""
                    val createdBy = cs.tags?.get("created_by")?.lowercase() ?: ""
                    if (excludedEditors.isNotEmpty() &&
                        excludedEditors.any { tags.contains(it) || createdBy.contains(it) }
                    ) {
                        return@filter false
                    }
                    true
                }

                val notifiableChangesets = if (settings.notifyOnNoviceChangesetsOnly) {
                    val noviceIds = userDao
                        .getUsersByIdsChunked(filteredChangesets.mapTo(mutableSetOf()) { it.uid })
                        .filter { it.isNewcomer }
                        .mapTo(mutableSetOf()) { it.id }
                    filteredChangesets.filter { it.uid in noviceIds }
                } else {
                    filteredChangesets
                }

                if (notifiableChangesets.isNotEmpty()) {
                    notificationHelper.createNotificationChannel()
                    notificationHelper.sendNewChangesetsNotification(
                        newChangesets = notifiableChangesets,
                        individual = settings.individualChangesetNotifications,
                        autoDismissHours = settings.notificationAutoDismissHours,
                        quietHours = settings.quietHoursEnabled
                    )
                }
            }

            val newest = changesets.maxByOrNull { it.createdAt } ?: return true
            settingsRepository.updateLastKnownChangesetId(maxId)
            settingsRepository.updateLastKnownChangesetDate(newest.createdAt)
            return true
        } else {
            Timber.d("No new changesets since last check.")
            return false
        }
    }

    private suspend fun checkNewMappers(changesets: List<OsmChangeset>, settings: AppSettings) {
        // The novice filter for changesets needs the same analysis even if mapper alerts are off.
        val needsNoviceClassification = settings.showNewChangesetNotifications &&
            settings.notifyOnNoviceChangesetsOnly
        if (!settings.showNotifications && !needsNoviceClassification) {
            Timber.d("Notifications disabled in settings")
            return
        }

        val notifiedIds = notifiedUserStorage.getAllNotifiedIds()
        val candidateUids = changesets.mapTo(mutableSetOf()) { it.uid }
            .filterNot { notifiedIds.contains(it.toString()) }
        if (candidateUids.isEmpty()) return

        // Only users missing from Room or older than the TTL need a network call.
        val now = System.currentTimeMillis()
        val cachedById = userDao.getUsersByIdsChunked(candidateUids.toSet()).associateBy { it.id }
        val staleUids = candidateUids.filter { uid ->
            val cached = cachedById[uid]
            cached == null || (now - cached.lastUpdated) > USER_CACHE_TTL_MS
        }

        val fetchedById = mutableMapOf<Long, OsmUser>()
        staleUids.chunked(USER_FETCH_BATCH_SIZE).forEach { chunk ->
            val result = osmRepository.fetchUsersDetails(chunk)
            val error = result.exceptionOrNull()
            if (error is RateLimitException) throw error
            result.getOrNull()?.forEach { fetchedById[it.id] = it }
        }

        val changesetsByUid = changesets.groupBy { it.uid }
        val welcomedIds = welcomedUserStorage.getAllWelcomedIds()
        val newcomers = mutableListOf<Triple<Long, String, String>>()
        val firstSightings = mutableListOf<Triple<Long, String, String>>()
        val newlyNotified = mutableSetOf<Long>()
        val usersToPersist = mutableListOf<UserEntity>()

        candidateUids.forEach { uid ->
            val user = fetchedById[uid] ?: cachedById[uid]?.toOsmUser() ?: return@forEach
            val userChangesets = changesetsByUid[uid].orEmpty()
            val analysis = UserAnalyzer.analyze(
                user = user,
                userChangesets = userChangesets,
                recentChangeset = userChangesets.maxByOrNull { it.id },
                isWelcomed = welcomedIds.contains(uid.toString())
            )

            // "First sighting" means the profile was not persisted by an earlier sync. The initial
            // scan (lastKnownId = 0) is the baseline, not a sighting.
            val alertAsFirstSighting = settings.notifyOnFirstUserSighting &&
                settings.lastKnownChangesetId != 0L &&
                !cachedById.containsKey(uid)

            when {
                analysis.isNewcomer && settings.notifyOnNewUserAreaActivity -> {
                    Timber.d("New mapper detected: ${user.displayName}")
                    newcomers.add(Triple(uid, user.displayName, settings.defaultAreaName))
                }

                alertAsFirstSighting -> {
                    firstSightings.add(Triple(uid, user.displayName, settings.defaultAreaName))
                }
            }

            if (analysis.isNewcomer) {
                newlyNotified.add(uid)
            }

            if (fetchedById.containsKey(uid)) {
                // Persist so the UI reuses this profile instead of fetching it again.
                val entity = user.toEntity(analysis)
                val cached = cachedById[uid]
                usersToPersist.add(
                    if (cached == null) {
                        entity
                    } else {
                        entity.copy(
                            osmchaLikes = cached.osmchaLikes,
                            osmchaDislikes = cached.osmchaDislikes,
                            osmchaLastChecked = cached.osmchaLastChecked,
                            // users.json carries no blocks: keep what the detail fetch found
                            blocksReceived = maxOf(cached.blocksReceived, entity.blocksReceived)
                        )
                    }
                )
            }
        }

        if (usersToPersist.isNotEmpty()) userDao.insertUsers(usersToPersist)

        if (settings.showNotifications) {
            if (newcomers.isNotEmpty()) {
                notificationHelper.sendNewMapperNotification(
                    newcomers = newcomers,
                    autoDismissHours = settings.notificationAutoDismissHours,
                    quietHours = settings.quietHoursEnabled
                )
            }

            if (firstSightings.isNotEmpty()) {
                notificationHelper.sendFirstSightingNotification(
                    users = firstSightings,
                    autoDismissHours = settings.notificationAutoDismissHours,
                    quietHours = settings.quietHoursEnabled
                )
            }
        }

        notifiedUserStorage.markAsNotifiedBatch(newlyNotified)
    }
}
