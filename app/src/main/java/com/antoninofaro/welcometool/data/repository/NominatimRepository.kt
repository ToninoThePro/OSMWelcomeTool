package com.antoninofaro.welcometool.data.repository

import com.antoninofaro.welcometool.data.model.Result
import com.antoninofaro.welcometool.data.model.safeApiCall
import com.antoninofaro.welcometool.data.network.NominatimApiService
import com.antoninofaro.welcometool.utils.Constants
import com.antoninofaro.welcometool.utils.GeoBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NominatimRepository @Inject constructor(
    private val nominatimApiService: NominatimApiService
) {

    companion object {
        const val MIN_INTERVAL_MS = 1000L // Nominatim usage policy: max 1 request per second
    }

    private val throttle = Mutex()
    private var lastRequestMs = 0L

    suspend fun searchAreas(query: String): Result<List<MonitoringArea>> {
        if (query.isBlank()) return Result.Success(emptyList())

        return throttle.withLock {
            if (lastRequestMs > 0L) {
                val elapsed = System.currentTimeMillis() - lastRequestMs
                if (elapsed < MIN_INTERVAL_MS) delay(MIN_INTERVAL_MS - elapsed)
            }
            lastRequestMs = System.currentTimeMillis()

            withContext(Dispatchers.IO) {
                safeApiCall {
                    val apiResults = nominatimApiService.searchPlaces(query)
                        .mapNotNull { place ->
                            val bbox = place.boundingBox.toOsmBboxOrNull() ?: return@mapNotNull null
                            MonitoringArea(
                                name = place.displayName,
                                bbox = bbox
                            )
                        }

                    val trimmed = query.trim().lowercase()
                    val isGlobalQuery = trimmed in setOf(
                        "world",
                        "mondo",
                        "earth",
                        "globo",
                        "global",
                        "pianeta",
                        "tutto"
                    )

                    if (isGlobalQuery && apiResults.none { it.bbox == Constants.WORLD_BBOX }) {
                        listOf(
                            MonitoringArea(
                                Constants.DEFAULT_AREA_NAME,
                                Constants.WORLD_BBOX
                            )
                        ) + apiResults
                    } else {
                        apiResults
                    }
                }.also { result ->
                    if (result.isError) {
                        Timber.e(result.exceptionOrNull(), "Errore ricerca aree Nominatim: $query")
                    }
                }
            }
        }
    }

    // Nominatim returns [south, north, west, east], GeoBox converts to west,south,east,north.
    private fun List<String>.toOsmBboxOrNull(): String? {
        return try {
            GeoBox.fromNominatim(this).toOsmParam()
        } catch (_: Exception) {
            null
        }
    }
}

