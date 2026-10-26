package com.antoninofaro.welcometool.data.network.interceptor

import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class OsmCacheControlInterceptorTest {

    @Test
    fun testInterceptor_whenCacheDisabled_addsNoStoreToResponse() {
        // Setup mock
        val settingsRepository: SettingsRepository = mock()
        whenever(settingsRepository.isOsmApiCacheEnabledOnce()).thenReturn(false)

        val interceptor = OsmCacheControlInterceptor(settingsRepository)

        val originalRequest =
            Request.Builder().url("https://api.openstreetmap.org/api/0.6/user/123").build()
        val originalResponse = Response.Builder()
            .request(originalRequest)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .build()

        val chain: Interceptor.Chain = mock()
        whenever(chain.request()).thenReturn(originalRequest)
        // It modifies request with no-cache and calls proceed
        whenever(chain.proceed(org.mockito.kotlin.any())).thenReturn(originalResponse)

        val finalResponse = interceptor.intercept(chain)

        val expectedHeader = "no-cache, no-store, must-revalidate"
        assertThat(finalResponse.header("Cache-Control")).isEqualTo(expectedHeader)
        assertThat(finalResponse.header("Pragma")).isEqualTo("no-cache")
    }

    @Test
    fun testInterceptor_usersJson_gets24hCacheControl() {
        val interceptor = OsmCacheControlInterceptor { true }

        val request = Request.Builder()
            .url("https://api.openstreetmap.org/api/0.6/users.json?users=1,2")
            .build()
        val response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .build()

        val chain: Interceptor.Chain = mock()
        whenever(chain.request()).thenReturn(request)
        whenever(chain.proceed(org.mockito.kotlin.any())).thenReturn(response)

        val finalResponse = interceptor.intercept(chain)

        assertThat(finalResponse.header("Cache-Control")).isEqualTo("public, max-age=86400")
    }
}
