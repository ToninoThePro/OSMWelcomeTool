package com.antoninofaro.welcometool.ui.screens.userlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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

enum class WelcomedFilterOption {
    ALL,
    ONLY_NOT_WELCOMED,
    ONLY_WELCOMED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomedFilterDialog(
    initialOption: WelcomedFilterOption,
    onDismiss: () -> Unit,
    onApplyOption: (WelcomedFilterOption) -> Unit
) {
    var selectedOption by remember(initialOption) { mutableStateOf(initialOption) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Stato Accoglienza") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Scegli quali utenti visualizzare in base allo stato di benvenuto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.padding(bottom = 12.dp))

                listOf(
                    WelcomedFilterOption.ALL to "Tutti gli utenti",
                    WelcomedFilterOption.ONLY_NOT_WELCOMED to
                        "Solo da accogliere (non ancora salutati)",
                    WelcomedFilterOption.ONLY_WELCOMED to "Solo già accolti"
                ).forEach { (option, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedOption = option }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedOption == option,
                            onClick = { selectedOption = option }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selectedOption ==
                                option
                            ) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApplyOption(selectedOption)
                    onDismiss()
                }
            ) {
                Text("Applica")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_btn))
            }
        }
    )
}
