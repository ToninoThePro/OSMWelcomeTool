package com.antoninofaro.welcometool.data.repository

import com.antoninofaro.welcometool.data.network.OsmChaResponse
import com.antoninofaro.welcometool.data.network.OsmChaService
import com.antoninofaro.welcometool.data.network.OsmChaUserResponse
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class OsmChaRepositoryTest {

    @Mock
    private lateinit var osmChaService: OsmChaService

    private lateinit var repository: OsmChaRepository

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        repository = OsmChaRepository(osmChaService)
    }

    @Test
    fun `getUserOsmChaStats returns correct counts for Antonino_Faro`() = runTest {
        val username = "Antonino_Faro"

        val likesResponse = OsmChaResponse(count = 3, features = emptyList())
        val dislikesResponse = OsmChaResponse(count = 2, features = emptyList())
        `when`(
            osmChaService.getCheckedChangesets(
                username,
                harmful = false,
                page = 1,
                pageSize = 1
            )
        ).thenReturn(likesResponse)
        `when`(
            osmChaService.getCheckedChangesets(
                username,
                harmful = true,
                page = 1,
                pageSize = 1
            )
        ).thenReturn(dislikesResponse)

        val result = repository.getUserOsmChaStats(username)

        assertThat(result.isSuccess).isTrue()
        val (likes, dislikes) = result.getOrNull()!!
        assertThat(likes).isEqualTo(3)
        assertThat(dislikes).isEqualTo(2)
    }

    @Test
    fun `getUserOsmChaStats handles 401 error gracefully`() = runTest {
        val username = "Antonino_Faro"

        val errorResponse = Response.error<OsmChaResponse>(401, "".toResponseBody())
        `when`(
            osmChaService.getCheckedChangesets(
                username,
                harmful = false,
                page = 1,
                pageSize = 1
            )
        ).thenThrow(
            HttpException(
                errorResponse
            )
        )

        val result = repository.getUserOsmChaStats(username)

        assertThat(result.isError).isTrue()
    }

    @Test
    fun `getUserOsmChaStats handles generic exception gracefully`() = runTest {
        val username = "Antonino_Faro"

        `when`(
            osmChaService.getCheckedChangesets(
                username,
                harmful = false,
                page = 1,
                pageSize = 1
            )
        ).thenThrow(RuntimeException("Network error"))

        val result = repository.getUserOsmChaStats(username)

        assertThat(result.isError).isTrue()
    }

    @Test
    fun `verifyTokenDetailed returns Success with username for valid token`() = runTest {
        `when`(osmChaService.getCurrentUser()).thenReturn(OsmChaUserResponse("testuser"))

        val result = repository.verifyTokenDetailed()

        assertThat(result).isInstanceOf(VerifyTokenResult.Success::class.java)
        assertThat((result as VerifyTokenResult.Success).username).isEqualTo("testuser")
    }

    @Test
    fun `verifyTokenDetailed returns Invalid for 401`() = runTest {
        val errorResponse = Response.error<OsmChaUserResponse>(401, "".toResponseBody())
        `when`(osmChaService.getCurrentUser()).thenThrow(HttpException(errorResponse))

        val result = repository.verifyTokenDetailed()

        assertThat(result).isInstanceOf(VerifyTokenResult.Invalid::class.java)
    }

    @Test
    fun `verifyTokenDetailed returns Error for 500 server error`() = runTest {
        val errorResponse = Response.error<OsmChaUserResponse>(500, "".toResponseBody())
        `when`(osmChaService.getCurrentUser()).thenThrow(HttpException(errorResponse))

        val result = repository.verifyTokenDetailed()

        assertThat(result).isInstanceOf(VerifyTokenResult.Error::class.java)
    }

    @Test
    fun `verifyTokenDetailed returns Error for IOException`() = runTest {
        org.mockito.Mockito.doAnswer { throw IOException("Connection refused") }
            .`when`(osmChaService).getCurrentUser()

        val result = repository.verifyTokenDetailed()

        assertThat(result).isInstanceOf(VerifyTokenResult.Error::class.java)
    }
}
