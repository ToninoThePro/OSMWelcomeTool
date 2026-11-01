package com.antoninofaro.welcometool.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.antoninofaro.welcometool.data.entity.ChangesetEntity

@Dao
abstract class ChangesetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertChangeset(changeset: ChangesetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertChangesets(changesets: List<ChangesetEntity>)

    @Transaction
    open suspend fun insertOrUpdateChangesets(changesets: List<ChangesetEntity>) {
        changesets.forEach { entity ->
            val existing = getChangesetById(entity.id)
            if (existing != null) {
                val merged = entity.copy(
                    createCount = if (existing.createCount > 0) {
                        existing.createCount
                    } else {
                        entity.createCount
                    },
                    modifyCount = if (existing.modifyCount > 0) {
                        existing.modifyCount
                    } else {
                        entity.modifyCount
                    },
                    deleteCount = if (existing.deleteCount > 0) {
                        existing.deleteCount
                    } else {
                        entity.deleteCount
                    },
                    isOsmchaChecked = existing.isOsmchaChecked || entity.isOsmchaChecked,
                    stopTracking = existing.stopTracking || entity.stopTracking,
                    fetchSource = if (
                        existing.fetchSource == "history" && entity.fetchSource != "history"
                    ) {
                        existing.fetchSource
                    } else {
                        entity.fetchSource
                    },
                    osmchaScore = existing.osmchaScore ?: entity.osmchaScore,
                    osmchaIsSuspect = existing.osmchaIsSuspect || entity.osmchaIsSuspect,
                    osmchaHarmful = existing.osmchaHarmful ?: entity.osmchaHarmful,
                    osmchaReasonsJson = existing.osmchaReasonsJson ?: entity.osmchaReasonsJson,
                    osmchaCheckUser = existing.osmchaCheckUser ?: entity.osmchaCheckUser,
                    lastUpdated = existing.lastUpdated,
                    etag = existing.etag ?: entity.etag,
                    lastModified = existing.lastModified ?: entity.lastModified
                )
                insertChangeset(merged)
            } else {
                insertChangeset(entity)
            }
        }
    }

    @Query("SELECT * FROM changesets WHERE id = :changesetId")
    abstract suspend fun getChangesetById(changesetId: Long): ChangesetEntity?

    @Query("SELECT MIN(createdAt) FROM changesets WHERE bbox = :bbox AND fetchSource = 'history'")
    abstract suspend fun getOldestChangesetDateForBBox(bbox: String): String?

    /** Used by size retention. Open changesets are still tracked by Phase B, so they stay. */
    @Query("DELETE FROM changesets WHERE open = 0 AND createdAt < :cutoff")
    abstract suspend fun deleteClosedBefore(cutoff: String): Int

    @Query("SELECT * FROM changesets WHERE open = 1 AND stopTracking = 0")
    abstract suspend fun getOpenChangesetsForTracking(): List<ChangesetEntity>

    @Query(
        """
        SELECT * FROM changesets 
        WHERE bbox = :bbox 
        ORDER BY createdAt DESC 
        LIMIT :limit OFFSET :offset
        """
    )
    abstract suspend fun getChangesetsForBBoxPage(
        bbox: String,
        limit: Int,
        offset: Int
    ): List<ChangesetEntity>

    @Query(
        """
        SELECT * FROM changesets 
        WHERE (uid = :uid AND :uid != 0) OR (:displayName != '' AND user = :displayName)
        ORDER BY createdAt DESC 
        LIMIT :limit
        """
    )
    abstract suspend fun getRecentChangesetsForUser(
        uid: Long,
        displayName: String,
        limit: Int = 3
    ): List<ChangesetEntity>

    @Query(
        """
        SELECT * FROM changesets 
        WHERE (:ignoreBBox = 1 OR bbox = :bbox) 
          AND (:userFilter = '' OR user = :userFilter)
          AND (:uidFilter = 0 OR uid = :uidFilter)
          AND (:searchTerm = '' 
            OR tagsJson LIKE '%' || :searchTerm || '%' ESCAPE '\' 
            OR user LIKE '%' || :searchTerm || '%' ESCAPE '\' 
            OR id LIKE '%' || :searchTerm || '%' ESCAPE '\')
          AND (:filterReviewRequested = 0 OR tagsJson LIKE '%"review_requested":"yes"%')
          AND (:filterAnomalies = 0 OR osmchaIsSuspect = 1 OR osmchaHarmful = 1)
          AND (:filterOnlyOpen = 0 OR open = 1)
          AND (:filterHasComments = 0 OR commentsCount > 0)
          AND (:filterOsmchaReviewMode = 0
               OR (:filterOsmchaReviewMode = 1 AND isOsmchaChecked = 0)
               OR (:filterOsmchaReviewMode = 2 AND isOsmchaChecked = 1)
               OR (:filterOsmchaReviewMode = 3 AND isOsmchaChecked = 1 AND osmchaHarmful = 0)
               OR (:filterOsmchaReviewMode = 4 AND isOsmchaChecked = 1 AND osmchaHarmful = 1))
        ORDER BY createdAt DESC 
        LIMIT :limit OFFSET :offset
        """
    )
    abstract suspend fun getChangesetsForBBoxFiltered(
        bbox: String,
        ignoreBBox: Boolean = false,
        userFilter: String = "",
        uidFilter: Long = 0L,
        searchTerm: String = "",
        filterReviewRequested: Boolean = false,
        filterAnomalies: Boolean = false,
        filterOnlyOpen: Boolean = false,
        filterHasComments: Boolean = false,
        filterOsmchaReviewMode: Int = 0,
        limit: Int = 100,
        offset: Int = 0
    ): List<ChangesetEntity>

    @Query(
        """
        UPDATE changesets 
        SET osmchaScore = :score, osmchaIsSuspect = :isSuspect, osmchaHarmful = :harmful, 
            osmchaReasonsJson = :reasonsJson, osmchaCheckUser = :checkUser, 
            createCount = :createCount, modifyCount = :modifyCount, deleteCount = :deleteCount, 
            isOsmchaChecked = 1, lastUpdated = :lastUpdated
        WHERE id = :changesetId
        """
    )
    abstract suspend fun updateOsmchaDetails(
        changesetId: Long,
        score: Int?,
        isSuspect: Boolean,
        harmful: Boolean?,
        reasonsJson: String?,
        checkUser: String?,
        createCount: Int,
        modifyCount: Int,
        deleteCount: Int,
        lastUpdated: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE changesets 
        SET createCount = :createCount, modifyCount = :modifyCount, 
            deleteCount = :deleteCount, isOsmchaChecked = 1, lastUpdated = :lastUpdated
        WHERE id = :changesetId
        """
    )
    abstract suspend fun updateDiffCounts(
        changesetId: Long,
        createCount: Int,
        modifyCount: Int,
        deleteCount: Int,
        lastUpdated: Long = System.currentTimeMillis()
    )

    @Query("UPDATE changesets SET isOsmchaChecked = 0")
    abstract suspend fun resetOsmchaCheckedState()

    @Query(
        """
        SELECT DISTINCT tagsJson FROM changesets 
        WHERE tagsJson IS NOT NULL AND tagsJson LIKE '%"created_by"%'
        """
    )
    abstract suspend fun getAllCreatedByTags(): List<String>

    @Query(
        """
        UPDATE changesets 
        SET open = :open, closedAt = :closedAt, numChanges = :numChanges, 
            commentsCount = :commentsCount, stopTracking = :stopTracking,
            tagsJson = :tagsJson, minLat = :minLat, minLon = :minLon,
            maxLat = :maxLat, maxLon = :maxLon,
            lastUpdated = :lastUpdated
        WHERE id = :changesetId
        """
    )
    abstract suspend fun updatePhaseBStatus(
        changesetId: Long,
        open: Boolean,
        closedAt: String?,
        numChanges: Int,
        commentsCount: Int,
        stopTracking: Boolean,
        tagsJson: String?,
        minLat: Double?,
        minLon: Double?,
        maxLat: Double?,
        maxLon: Double?,
        lastUpdated: Long = System.currentTimeMillis()
    )
}
