package com.antoninofaro.welcometool.data.repository

import com.antoninofaro.welcometool.data.network.NominatimApiService
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class NominatimRepositoryTest {

    private val apiService = mock<NominatimApiService>()
    private val repository = NominatimRepository(apiService)

    @Test
    fun `concurrent searches never reach Nominatim at the same time`() = runTest {
        val inFlight = AtomicInteger()
        val maxConcurrent = AtomicInteger()
        whenever(apiService.searchPlaces(any(), any(), any(), any())).thenAnswer {
            maxConcurrent.set(maxOf(maxConcurrent.get(), inFlight.incrementAndGet()))
            inFlight.decrementAndGet()
            emptyList<com.antoninofaro.welcometool.data.network.NominatimPlace>()
        }

        coroutineScope {
            repeat(3) { index -> async { repository.searchAreas("area $index") } }
        }

        assertThat(maxConcurrent.get()).isEqualTo(1)
    }
}
