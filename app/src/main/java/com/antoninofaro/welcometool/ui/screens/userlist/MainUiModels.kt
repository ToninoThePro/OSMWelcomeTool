package com.antoninofaro.welcometool.ui.screens.userlist

import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.domain.UserAnalysis
import com.antoninofaro.welcometool.utils.Constants

data class UserUiModel(
    val user: OsmUser,
    val analysis: UserAnalysis,
    val lastUpdated: Long = 0L,
    val osmchaLastChecked: Long = 0L,
)

enum class OsmchaState { NoToken, Loading, Loaded, Error }

data class MainUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isPaging: Boolean = false,
    val users: List<UserUiModel> = emptyList(),
    val errorMessage: String? = null,
    val hasReachedEnd: Boolean = false,
    val isHistoricalExhausted: Boolean = false,
    val selectedBBox: String = Constants.WORLD_BBOX,
    val searchTerm: String = "",
    val minChanges: Int = 0,
    val filterIsNewcomer: Boolean = false,
    val filterIsReturning: Boolean = false,
    val filterIsPowerUser: Boolean = false,
    val filterIsRegular: Boolean = false,
    val filterOnlyNotWelcomed: Boolean = false,
    val filterOnlyWelcomed: Boolean = false,
    val osmchaState: OsmchaState = OsmchaState.NoToken,
    val osmchaLikes: Int = 0,
    val osmchaDislikes: Int = 0,
    val isOnline: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
)
