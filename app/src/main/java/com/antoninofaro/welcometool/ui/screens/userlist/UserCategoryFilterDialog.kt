package com.antoninofaro.welcometool.ui.screens.userlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R

data class UserCategoriesState(
    val isNewcomer: Boolean = false,
    val isRegular: Boolean = false,
    val isReturning: Boolean = false,
    val isPowerUser: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserCategoryFilterDialog(
    initialState: UserCategoriesState,
    onDismiss: () -> Unit,
    onApplyCategories: (UserCategoriesState) -> Unit
) {
    var state by remember(initialState) { mutableStateOf(initialState) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Categoria Utente") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Filtra la lista in base alla categoria degli utenti.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                CategoryCheckboxRow(
                    title = stringResource(R.string.novices),
                    subtitle = "Account con meno di 60 giorni",
                    checked = state.isNewcomer,
                    onCheckedChange = { state = state.copy(isNewcomer = it) }
                )

                CategoryCheckboxRow(
                    title = "Regolari",
                    subtitle = "Mappers attivi con profilo regolare",
                    checked = state.isRegular,
                    onCheckedChange = { state = state.copy(isRegular = it) }
                )

                CategoryCheckboxRow(
                    title = stringResource(R.string.returning_filter),
                    subtitle = "Inattivi da > 365 giorni o < 300 edizioni",
                    checked = state.isReturning,
                    onCheckedChange = { state = state.copy(isReturning = it) }
                )

                CategoryCheckboxRow(
                    title = stringResource(R.string.power_users),
                    subtitle = "Mappers con oltre 1000 edizioni",
                    checked = state.isPowerUser,
                    onCheckedChange = { state = state.copy(isPowerUser = it) }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApplyCategories(state)
                    onDismiss()
                }
            ) {
                Text("Applica")
            }
        },
        dismissButton = {
            Row {
                if (state.isNewcomer || state.isRegular || state.isReturning || state.isPowerUser) {
                    TextButton(onClick = { state = UserCategoriesState() }) {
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

@Composable
private fun CategoryCheckboxRow(
    title: String,
    subtitle: String,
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
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
