package com.antoninofaro.welcometool.ui.screens.settings

import android.app.Application
import com.antoninofaro.welcometool.data.cache.CacheRegistry
import com.antoninofaro.welcometool.data.cache.CacheSizeCalculator
import com.antoninofaro.welcometool.data.local.AppDatabase
import com.antoninofaro.welcometool.data.repository.AppSettings
import com.antoninofaro.welcometool.data.repository.NominatimRepository
import com.antoninofaro.welcometool.data.repository.NotifiedUserStorage
import com.antoninofaro.welcometool.data.repository.OsmChaRepository
import com.antoninofaro.welcometool.data.repository.SettingsRepository
import com.antoninofaro.welcometool.data.repository.VerifyTokenResult
import com.antoninofaro.welcometool.data.repository.WelcomedUserStorage
import com.antoninofaro.welcometool.utils.NotificationHelper
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val application = mock<Application>()
    private val settingsRepository = mock<SettingsRepository>()
    private val nominatimRepository = mock<NominatimRepository>()
    private val notifiedUserStorage = mock<NotifiedUserStorage>()
    private val welcomedUserStorage = mock<WelcomedUserStorage>()
    private val osmChaRepository = mock<OsmChaRepository>()
    private val notificationHelper = mock<NotificationHelper>()
    private val cacheRegistry = mock<CacheRegistry>()
    private val cacheSizeCalculator = mockk<CacheSizeCalculator>()
    private val changesetDao = mock<com.antoninofaro.welcometool.data.local.dao.ChangesetDao>()
    private val appDatabase = mock<AppDatabase>()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        whenever(appDatabase.changesetDao()).thenReturn(changesetDao)
        runBlocking { whenever(changesetDao.getAllCreatedByTags()).thenReturn(emptyList()) }
        whenever(settingsRepository.settingsFlow).thenReturn(flowOf(AppSettings()))
        whenever(cacheRegistry.getCategories()).thenReturn(emptyList())
        whenever(application.getString(any())).thenReturn("")

        viewModel = SettingsViewModel(
            application = application,
            settingsRepository = settingsRepository,
            nominatimRepository = nominatimRepository,
            notifiedUserStorage = notifiedUserStorage,
            welcomedUserStorage = welcomedUserStorage,
            osmChaRepository = osmChaRepository,
            notificationHelper = notificationHelper,
            cacheRegistry = cacheRegistry,
            cacheSizeCalculator = cacheSizeCalculator,
            appDatabase = appDatabase
        )
    }

    @After
    fun cleanup() {
        Dispatchers.resetMain()
    }

    @Test
    fun `updateOsmchaToken emits Success and saves username on valid token`() = runTest {
        whenever(osmChaRepository.verifyTokenDetailed())
            .thenReturn(VerifyTokenResult.Success("mario_rossi"))

        viewModel.updateOsmchaToken("abcdef1234567890abcdef1234567890abcdef12")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.tokenVerification.value
        assertThat(state).isInstanceOf(TokenVerificationState.Success::class.java)
        assertThat((state as TokenVerificationState.Success).username).isEqualTo("mario_rossi")
        verify(settingsRepository).updateVerifiedOsmchaUsername("mario_rossi")
    }

    @Test
    fun `updateOsmchaToken clears token and emits Error on 401`() = runTest {
        whenever(osmChaRepository.verifyTokenDetailed())
            .thenReturn(VerifyTokenResult.Invalid("Token non valido"))

        viewModel.updateOsmchaToken("abcdef1234567890abcdef1234567890abcdef12")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.tokenVerification.value
        assertThat(state).isInstanceOf(TokenVerificationState.Error::class.java)
        verify(settingsRepository).clearOsmchaToken()
    }

    @Test
    fun `updateOsmchaToken keeps token and emits Error on network failure`() = runTest {
        whenever(osmChaRepository.verifyTokenDetailed())
            .thenReturn(VerifyTokenResult.Error("Connection error"))

        viewModel.updateOsmchaToken("abcdef1234567890abcdef1234567890abcdef12")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.tokenVerification.value
        assertThat(state).isInstanceOf(TokenVerificationState.Error::class.java)
        verify(settingsRepository, never()).clearOsmchaToken()
    }

    @Test
    fun `updateOsmchaToken emits Idle for blank token`() = runTest {
        viewModel.updateOsmchaToken("")
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.tokenVerification.value)
            .isInstanceOf(TokenVerificationState.Idle::class.java)
        verify(osmChaRepository, never()).verifyTokenDetailed()
    }

    @Test
    fun `reverifyOsmchaToken clears token with Idle when silent and 401`() = runTest {
        val testToken = "saved_token_40_chars_long_0123456789abc"
        whenever(settingsRepository.getOsmchaTokenOnce()).thenReturn(testToken)
        whenever(osmChaRepository.verifyTokenDetailed())
            .thenReturn(VerifyTokenResult.Invalid("Token non valido"))

        viewModel.reverifyOsmchaToken(silent = true)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.tokenVerification.value)
            .isInstanceOf(TokenVerificationState.Idle::class.java)
        verify(settingsRepository).clearOsmchaToken()
    }

    @Test
    fun `reverifyOsmchaToken clears token with Error when not silent and 401`() = runTest {
        val testToken = "saved_token_40_chars_long_0123456789abc"
        whenever(settingsRepository.getOsmchaTokenOnce()).thenReturn(testToken)
        whenever(osmChaRepository.verifyTokenDetailed())
            .thenReturn(VerifyTokenResult.Invalid("Token non valido"))

        viewModel.reverifyOsmchaToken(silent = false)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.tokenVerification.value)
            .isInstanceOf(TokenVerificationState.Error::class.java)
        verify(settingsRepository).clearOsmchaToken()
    }

    @Test
    fun `reverifyOsmchaToken does nothing when no token saved`() = runTest {
        whenever(settingsRepository.getOsmchaTokenOnce()).thenReturn("")

        viewModel.reverifyOsmchaToken()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.tokenVerification.value)
            .isInstanceOf(TokenVerificationState.Idle::class.java)
        verify(osmChaRepository, never()).verifyTokenDetailed()
    }

    @Test
    fun `clearOsmchaToken clears token and emits Idle`() = runTest {
        viewModel.clearOsmchaToken()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.tokenVerification.value)
            .isInstanceOf(TokenVerificationState.Idle::class.java)
        verify(settingsRepository).clearOsmchaToken()
    }

    @Test
    fun `updateIndividualChangesetNotifications calls repository`() = runTest {
        viewModel.updateIndividualChangesetNotifications(true)
        testDispatcher.scheduler.advanceUntilIdle()
        verify(settingsRepository).updateIndividualChangesetNotifications(true)
    }

    @Test
    fun `updateNotificationAutoDismissHours calls repository`() = runTest {
        viewModel.updateNotificationAutoDismissHours(12)
        testDispatcher.scheduler.advanceUntilIdle()
        verify(settingsRepository).updateNotificationAutoDismissHours(12)
    }

    @Test
    fun `updateFilterEditorQuery writes only the last keystroke after debounce`() = runTest {
        viewModel.updateFilterEditorQuery("S")
        viewModel.updateFilterEditorQuery("St")
        viewModel.updateFilterEditorQuery("StreetComplete")
        testDispatcher.scheduler.advanceUntilIdle()

        verify(settingsRepository, never()).updateFilterEditorQuery("S")
        verify(settingsRepository, never()).updateFilterEditorQuery("St")
        verify(settingsRepository).updateFilterEditorQuery("StreetComplete")
    }
}
