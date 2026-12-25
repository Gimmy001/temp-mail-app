package com.tempmail.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tempmail.app.model.MailDomain

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAddressDialog(
    domains: List<MailDomain>,
    isLoadingDomains: Boolean,
    isCreating: Boolean,
    errorMessage: String?,
    hasExistingMessages: Boolean,
    onGenerateRandom: () -> Unit,
    onCreateCustom: (localPart: String, domain: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf(domains.firstOrNull()?.domain ?: "") }
    var domainMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(domains) {
        if (selectedDomain.isEmpty() && domains.isNotEmpty()) {
            selectedDomain = domains.first().domain
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "New disposable address",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasExistingMessages) {
                    Text(
                        text = "Switching replaces your current inbox. You won't be able to view previous messages once replaced.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = onGenerateRandom,
                    enabled = !isCreating,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Creating...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Random Address")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = "OR CUSTOM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    enabled = !isCreating,
                    label = { Text("Username") },
                    placeholder = { Text("e.g. newsletter.2026") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isLoadingDomains) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Loading domains...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (domains.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = domainMenuExpanded,
                        onExpandedChange = { if (!isCreating) domainMenuExpanded = !domainMenuExpanded },
                    ) {
                        OutlinedTextField(
                            value = if (selectedDomain.isNotBlank()) "@$selectedDomain" else "",
                            onValueChange = {},
                            readOnly = true,
                            enabled = !isCreating,
                            label = { Text("Domain") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = domainMenuExpanded)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = domainMenuExpanded,
                            onDismissRequest = { domainMenuExpanded = false },
                        ) {
                            domains.forEach { domain ->
                                DropdownMenuItem(
                                    text = { Text("@${domain.domain}") },
                                    onClick = {
                                        selectedDomain = domain.domain
                                        domainMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreateCustom(username, selectedDomain.ifBlank { null }) },
                enabled = !isCreating && username.trim().length >= 3,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Use Custom")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isCreating,
            ) {
                Text("Cancel")
            }
        },
    )
}
