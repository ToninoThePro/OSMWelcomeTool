package com.antoninofaro.welcometool.ui.screens.changesets

import com.antoninofaro.welcometool.data.model.ChangedElementGroup
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.utils.Constants

data class ChangesetsUiState(
    val changesets: List<ChangesetUiModel> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isPaging: Boolean = false,
    val dbOffset: Int = 0,
    val errorMessage: String? = null,
    val hasReachedEnd: Boolean = false,
    val searchTerm: String = "",
    val userFilter: String = "",
    val uidFilter: Long = 0L,
    val includeOutsideBBox: Boolean = false,
    val isSearchingById: Boolean = false,
    val filterReviewRequested: Boolean = false,
    val filterAnomalies: Boolean = false,
    val selectedEditors: Set<String> = emptySet(),
    val filterOnlyOpen: Boolean = false,
    val filterHasComments: Boolean = false,
    val osmchaReviewFilter: OsmchaReviewFilterOption = OsmchaReviewFilterOption.ALL,
    val isOsmchaEnabled: Boolean = false,
    val selectedBBox: String = Constants.WORLD_BBOX,
    val selectedAreaName: String = Constants.DEFAULT_AREA_NAME,
    val isOnline: Boolean = true,
    val selectedChangesetElements: ChangedElementGroup? = null,
    val isElementsLoading: Boolean = false,
    val isDetailRefreshing: Boolean = false
)
