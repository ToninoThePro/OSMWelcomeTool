package com.antoninofaro.welcometool.data.repository

import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.model.log
import com.antoninofaro.welcometool.data.model.safeApiCall
import com.antoninofaro.welcometool.data.network.OsmChaService
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed class VerifyTokenResult {
    data class Success(val username: String) : VerifyTokenResult()
    data class Invalid(val message: String) : VerifyTokenResult()
    data class Error(val message: String) : VerifyTokenResult()
}

@Singleton
class OsmChaRepository @Inject constructor(
    private val osmChaService: OsmChaService
) {

    suspend fun getUserOsmChaStats(username: String): Result<Pair<Int, Int>> {
        val result = safeApiCall {
            val likesResponse =
                osmChaService.getCheckedChangesets(username, harmful = false, pageSize = 1)
            val dislikesResponse =
                osmChaService.getCheckedChangesets(username, harmful = true, pageSize = 1)
            Pair(likesResponse.count, dislikesResponse.count)
        }
        return result.log(
            errorMsg = "OSMCha request failed for $username",
            successMsg = { "OSMCha $username: ${it.first}L/${it.second}D" }
        )
    }

    suspend fun verifyTokenDetailed(): VerifyTokenResult {
        return try {
            val response = osmChaService.getCurrentUser()
            VerifyTokenResult.Success(response.username)
        } catch (e: HttpException) {
            if (e.code() == 401) {
                VerifyTokenResult.Invalid(e.message() ?: "Token non valido")
            } else {
                VerifyTokenResult.Error(e.message() ?: "Errore del server")
            }
        } catch (e: IOException) {
            VerifyTokenResult.Error(e.message ?: "Errore di connessione")
        } catch (e: Exception) {
            VerifyTokenResult.Error(e.message ?: "Errore sconosciuto")
        }
    }

    suspend fun getChangesetDetail(
        changesetId: Long,
        forceRefresh: Boolean = false
    ): Result<com.antoninofaro.welcometool.data.network.OsmChaChangesetDetailResponse> {
        return safeApiCall {
            val cacheControl = if (forceRefresh) "no-cache" else null
            osmChaService.getChangesetDetail(changesetId, cacheControl)
        }.also { result ->
            if (result.isError) {
                val ex = result.exceptionOrNull()
                if (ex is HttpException && ex.code() == 401) {
                    Timber.d("OsmCha token required for changeset detail (HTTP 401)")
                } else if (ex is HttpException && ex.code() == 404) {
                    Timber.d("Changeset $changesetId not indexed in OsmCha yet (HTTP 404)")
                } else {
                    Timber.e(ex, "Error fetching OsmCha changeset detail for id: $changesetId")
                }
            } else {
                Timber.d("Successfully fetched OsmCha changeset detail for id: $changesetId")
            }
        }
    }
}