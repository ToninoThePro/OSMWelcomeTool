package com.antoninofaro.welcometool.ui.screens.changesets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R

enum class OsmchaReviewFilterOption {
    ALL,
    UNREVIEWED,
    REVIEWED_ANY,
    REVIEWED_GOOD,
    REVIEWED_HARMFUL
}

data class AdvancedFiltersState(
    val filterReviewRequested: Boolean = false,
    val filterOnlyOpen: Boolean = false,
    val filterHasComments: Boolean = false,
    val filterAnomalies: Boolean = false,
    val osmchaReviewFilter: OsmchaReviewFilterOption = OsmchaReviewFilterOption.ALL
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedChangesetFiltersDialog(
    initialState: AdvancedFiltersState,
    isOsmchaEnabled: Boolean,
    onDismiss: () -> Unit,
    onApplyFilters: (AdvancedFiltersState) -> Unit
) {
    var state by remember(initialState) { mutableStateOf(initialState) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.FilterList,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Filtri Avanzati Changeset") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "FILTRI GENERALI",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                FilterSwitchRow(
                    title = "Richiesta Revisione (Review Requested)",
                    checked = state.filterReviewRequested,
                    onCheckedChange = { state = state.copy(filterReviewRequested = it) }
                )

                FilterSwitchRow(
                    title = "Solo Changeset Aperti",
                    checked = state.filterOnlyOpen,
                    onCheckedChange = { state = state.copy(filterOnlyOpen = it) }
                )

                FilterSwitchRow(
                    title = "Solo con Commenti / Discussioni",
                    checked = state.filterHasComments,
                    onCheckedChange = { state = state.copy(filterHasComments = it) }
                )

                if (isOsmchaEnabled) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Text(
                        "FILTRI OSMCHA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FilterSwitchRow(
                        title = "Sospetti o con Anomalie OSMCha",
                        checked = state.filterAnomalies,
                        onCheckedChange = { state = state.copy(filterAnomalies = it) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Stato Voto / Revisione OSMCha:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    listOf(
                        OsmchaReviewFilterOption.ALL to "Tutti i changeset",
                        OsmchaReviewFilterOption.UNREVIEWED to "Non ancora revisionati",
                        OsmchaReviewFilterOption.REVIEWED_ANY to "Tutti i già revisionati",
                        OsmchaReviewFilterOption.REVIEWED_GOOD to "Votati Buoni 👍",
                        OsmchaReviewFilterOption.REVIEWED_HARMFUL to "Votati Dannosi 👎"
                    ).forEach { (option, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { state = state.copy(osmchaReviewFilter = option) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.osmchaReviewFilter == option,
                                onClick = { state = state.copy(osmchaReviewFilter = option) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Attiva il Token OSMCha nelle Impostazioni per sbloccare i filtri di sospetti e revisioni.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApplyFilters(state)
                    onDismiss()
                }
            ) {
                Text("Applica")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    state = AdvancedFiltersState()
                }) {
                    Text("Azzera")
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel_btn))
                }
            }
        }
    )
}

@Composable
private fun FilterSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}