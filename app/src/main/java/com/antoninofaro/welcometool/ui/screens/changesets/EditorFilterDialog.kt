package com.antoninofaro.welcometool.ui.screens.changesets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorFilterDialog(
    selectedEditors: Set<String>,
    knownEditors: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onApplyEditors: (Set<String>) -> Unit
) {
    val defaultEditors = listOf(
        "StreetComplete", "JOSM", "iD", "Vespucci", "Every Door", "Rapid", "Go Map!!", "OsmAnd", "Maps.me"
    )
    val allEditors = remember(knownEditors) {
        (defaultEditors + knownEditors).distinct().sorted()
    }
    var tempSelected by remember(selectedEditors) { mutableStateOf(selectedEditors) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Build,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Filtra per Editor") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Seleziona uno o più editor per mostrare solo i changeset creati con essi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(allEditors) { editor ->
                        val isChecked = editor in tempSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tempSelected = if (isChecked) {
                                        tempSelected - editor
                                    } else {
                                        tempSelected + editor
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    tempSelected = if (checked) {
                                        tempSelected + editor
                                    } else {
                                        tempSelected - editor
                                    }
                                }
                            )
                            Text(
                                text = editor,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApplyEditors(tempSelected)
                    onDismiss()
                }
            ) {
                Text("Applica")
            }
        },
        dismissButton = {
            Row {
                if (tempSelected.isNotEmpty()) {
                    TextButton(onClick = { tempSelected = emptySet() }) {
                        Text("Azzera")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel_btn))
                }
            }
        }
    )
}
