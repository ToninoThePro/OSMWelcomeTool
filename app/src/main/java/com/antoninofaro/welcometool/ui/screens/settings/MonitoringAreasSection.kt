package com.antoninofaro.welcometool.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.repository.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitoringAreasSection(
    viewModel: SettingsViewModel,
    settings: AppSettings,
    expandedSections: Set<String>,
    onToggle: (String) -> Unit,
    onShowSearchAreaDialog: () -> Unit
) {
    val isExpanded = "areas" in expandedSections

    ExpandableSettingsSection(
        icon = Icons.Default.LocationOn,
        title = stringResource(R.string.monitoring_areas_section),
        isExpanded = isExpanded,
        onToggle = { onToggle("areas") }
    ) {
        FilledTonalButton(
            onClick = onShowSearchAreaDialog,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.add_area_desc))
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.saved_areas_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))

        var expandedBBox by rememberSaveable { mutableStateOf<String?>(null) }

        settings.monitoringAreas.forEach { area ->
            SavedAreaItem(
                area = area,
                isDefault = settings.defaultBBox == area.bbox,
                canRemove = settings.monitoringAreas.size > 1,
                isExpanded = expandedBBox == area.bbox,
                onToggleExpand = {
                    expandedBBox = if (expandedBBox == area.bbox) null else area.bbox
                },
                onSetDefault = { viewModel.setDefaultMonitoringArea(area) },
                onRemove = { viewModel.removeMonitoringArea(area.bbox) }
            )
        }
    }
}
