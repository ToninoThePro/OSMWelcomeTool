package com.antoninofaro.welcometool.data.repository

import com.antoninofaro.welcometool.data.model.ChangedElementGroup
import com.antoninofaro.welcometool.data.model.OsmChangeset
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.model.safeApiCall
import com.antoninofaro.welcometool.data.network.OsmApiService
import com.antoninofaro.welcometool.domain.OsmChangeParser
import com.antoninofaro.welcometool.utils.Constants
import com.antoninofaro.welcometool.utils.filterForAreaBBox
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * User found by name, plus their newest changeset: it comes for free with the username lookup,
 * so callers do not need a second request to know when the user was last active.
 */
data class UserSearchHit(
    val user: OsmUser,
    val latestChangeset: OsmChangeset
)

/**
 * Repository handling interactions with the OpenStreetMap API.
 * Uses [safeApiCall] to capture and return standard [Result] objects,
 * preventing exceptions from propagating up.
 */
@Singleton
class OsmRepository @Inject constructor(
    private val apiService: OsmApiService
) {

    suspend fun fetchChangesetById(changesetId: Long): Result<OsmChangeset> {
        return safeApiCall {
            val response = apiService.getChangesetById(changesetId)
            response.changeset
                ?: throw Exception("Changeset $changesetId not found")
        }.also { result ->
            if (result.isError) {
                Timber.e(result.exceptionOrNull(), "Error fetching changeset by id: $changesetId")
            } else {
                Timber.d("Successfully fetched changeset by id: $changesetId")
            }
        }
    }

    /**
     * Fetches the most recent changesets within a specified bounding box and optional time range.
     *
     * @param bbox Bounding box string matching "min_lon,min_lat,max_lon,max_lat".
     * @param timeRange Optional comma-separated time range to limit results, formatted as
     *   "start_time,end_time".
     * @param limit Maximum number of changesets to return.
     * @return A [Result] containing a list of [OsmChangeset] objects if
     *   successful, or an error state.
     */
    suspend fun fetchRecentChangesets(
        bbox: String = Constants.WORLD_BBOX,
        timeRange: String? = null,
        limit: Int? = null
    ): Result<List<OsmChangeset>> {
        return safeApiCall {
            val response = apiService.getRecentChangesets(bbox, timeRange, limit)
            response.changesets.filterForAreaBBox(bbox)
        }.also { result ->
            if (result.isError) {
                Timber.e(
                    result.exceptionOrNull(),
                    "Error fetching recent changesets for bbox: $bbox"
                )
            } else {
                val size = result.getOrNull()?.size ?: 0
                Timber.d("Successfully fetched $size changesets for bbox: $bbox")
            }
        }
    }

    suspend fun fetchUserDetail(userId: Long): Result<OsmUser> {
        return safeApiCall {
            val response = apiService.getUserDetail(userId)
            response.user
        }.also { result ->
            if (result.isError) {
                Timber.e(result.exceptionOrNull(), "Error fetching user detail for userId: $userId")
            } else {
                Timber.d("Successfully fetched user: ${result.getOrNull()?.displayName}")
            }
        }
    }

    suspend fun fetchUsersDetails(userIds: List<Long>): Result<List<OsmUser>> {
        if (userIds.isEmpty()) return Result.Success(emptyList())
        return safeApiCall {
            val response = apiService.getUsersDetails(userIds.joinToString(","))
            response.users.map { it.user }
        }.also { result ->
            if (result.isError) {
                Timber.e(result.exceptionOrNull(), "Error fetching users details for ids: $userIds")
            } else {
                Timber.d("Successfully fetched ${result.getOrNull()?.size ?: 0} users details")
            }
        }
    }

    suspend fun fetchUserChangesets(
        userId: Long,
        bbox: String,
        limit: Int = 100
    ): Result<List<OsmChangeset>> {
        return fetchUserChangesets(
            userId = userId,
            bbox = bbox,
            username = null,
            timeRange = null,
            limit = limit
        )
    }

    suspend fun fetchUserChangesets(
        userId: Long? = null,
        bbox: String? = null,
        username: String? = null,
        timeRange: String? = null,
        limit: Int = 100
    ): Result<List<OsmChangeset>> {
        return safeApiCall {
            val response = apiService.getUserChangesets(
                userId = if (userId != null && userId > 0L) userId else null,
                bbox = bbox,
                limit = limit,
                username = if (!username.isNullOrBlank()) username else null,
                time = timeRange
            )
            val list = response.changesets
            if (!bbox.isNullOrBlank() && bbox != Constants.WORLD_BBOX) {
                list.filterForAreaBBox(bbox).sortedByDescending { it.createdAt }
            } else {
                list.sortedByDescending { it.createdAt }
            }
        }.also { result ->
            if (result.isError) {
                Timber.e(
                    result.exceptionOrNull(),
                    "Error fetching changesets for userId: $userId / username: $username"
                )
            } else {
                val size = result.getOrNull()?.size ?: 0
                Timber.d("Successfully fetched $size changesets for user $userId / $username")
            }
        }
    }

    suspend fun fetchUserChangesetsAnywhere(
        userId: Long,
        limit: Int = 100
    ): Result<List<OsmChangeset>> {
        return safeApiCall {
            val response = apiService.getUserChangesetsAnywhere(userId, limit)
            response.changesets.sortedByDescending { it.createdAt }
        }.also { result ->
            if (result.isError) {
                Timber.e(
                    result.exceptionOrNull(),
                    "Error fetching changesets anywhere for userId: $userId"
                )
            } else {
                val size = result.getOrNull()?.size ?: 0
                Timber.d("Successfully fetched $size changesets anywhere for user $userId")
            }
        }
    }

    suspend fun fetchChangesetsByIds(
        ids: List<Long>
    ): Result<List<OsmChangeset>> {
        if (ids.isEmpty()) return Result.Success(emptyList())
        return safeApiCall {
            val response = apiService.getChangesetsByIds(ids.joinToString(","))
            response.changesets
        }.also { result ->
            if (result.isError) {
                Timber.e(result.exceptionOrNull(), "Error fetching changesets by ids: $ids")
            } else {
                Timber.d("Successfully fetched ${result.getOrNull()?.size ?: 0} changesets by ids")
            }
        }
    }

    suspend fun searchUserByUsername(username: String): Result<UserSearchHit> {
        return safeApiCall {
            val changesetResponse = apiService.getChangesetsByUsername(username)
            val latestChangeset = changesetResponse.changesets.firstOrNull()
                ?: throw Exception("User not found or no changesets available for: $username")
            val userResponse = apiService.getUserDetail(latestChangeset.uid)
            UserSearchHit(userResponse.user, latestChangeset)
        }.also { result ->
            if (result.isError) {
                Timber.e(result.exceptionOrNull(), "Error searching user by username: $username")
            } else {
                val name = result.getOrNull()?.user?.displayName
                Timber.d("Successfully found user: $name")
            }
        }
    }

    suspend fun fetchChangesetDownload(
        changesetId: Long
    ): Result<ChangedElementGroup> {
        return safeApiCall {
            val response = apiService.getChangesetDownload(changesetId)
            val xmlString = response.string()
            OsmChangeParser.parse(xmlString)
        }.also { result ->
            if (result.isError) {
                Timber.e(
                    result.exceptionOrNull(),
                    "Error fetching changeset download for id: $changesetId"
                )
            } else {
                Timber.d("Successfully fetched changeset download for id: $changesetId")
            }
        }
    }
}
