package com.tempmail.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tempmail.app.model.MailDomain
import com.tempmail.app.ui.theme.LocalGhostGlass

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
    val glass = LocalGhostGlass.current
    val haptics = LocalHapticFeedback.current
    var username by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf(domains.firstOrNull()?.domain ?: "") }
    var domainMenuExpanded by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var shakeCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(domains) {
        if (selectedDomain.isEmpty() && domains.isNotEmpty()) {
            selectedDomain = domains.first().domain
        }
    }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            shakeCount += 1
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Dialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Deep dimmed backdrop scrim so background text never bleeds through
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC20E0512))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isCreating,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .errorShake(shakeCount)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(28.dp),
                color = if (glass.isDark) Color(0xF52A1430) else Color(0xFAFFF6FB),
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(glass.glassHighlight, glass.accentPink.copy(alpha = 0.55f), glass.accentLavender.copy(alpha = 0.45f)),
                    ),
                ),
                shadowElevation = 18.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GhostMascot(
                            size = 34.dp,
                            mood = if (!errorMessage.isNullOrBlank() || localError != null) GhostMood.SAD else GhostMood.HAPPY,
                            moodTrigger = shakeCount,
                        )
                        Text(
                            text = "New Ghost Address",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (hasExistingMessages) {
                        Text(
                            text = "Switching replaces your current locked inbox session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onGenerateRandom()
                        },
                        enabled = !isCreating,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.accentPink,
                            contentColor = Color.White,
                        ),
                    ) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Summoning...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Shuffle Random Address")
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
                        onValueChange = {
                            username = it
                            if (localError != null) localError = null
                        },
                        enabled = !isCreating,
                        label = { Text("Username") },
                        placeholder = { Text("e.g. ghost.otp") },
                        isError = localError != null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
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
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(
                                expanded = domainMenuExpanded,
                                onDismissRequest = { domainMenuExpanded = false },
                                shape = RoundedCornerShape(18.dp),
                                containerColor = if (glass.isDark) Color(0xF5301738) else Color(0xFAFFF5FA),
                                border = BorderStroke(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            glass.glassHighlight,
                                            glass.accentPink.copy(alpha = 0.45f),
                                        ),
                                    ),
                                ),
                            ) {
                                domains.forEachIndexed { idx, domain ->
                                    val badge = when {
                                        idx == 0 -> "Fast"
                                        domain.domain.endsWith(".in") || domain.domain.endsWith(".info") || domain.domain.endsWith(".pink") -> "Alt"
                                        else -> null
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "@${domain.domain}",
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                if (badge != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = if (badge == "Fast") {
                                                            glass.accentPink.copy(alpha = 0.22f)
                                                        } else {
                                                            glass.accentLavender.copy(alpha = 0.22f)
                                                        },
                                                    ) {
                                                        Text(
                                                            text = badge,
                                                            color = if (badge == "Fast") glass.accentPink else glass.accentLavender,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onClick = {
                                            selectedDomain = domain.domain
                                            domainMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    val displayedError = localError ?: errorMessage
                    if (!displayedError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = displayedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isCreating,
                        ) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val trimmed = username.trim()
                                if (trimmed.length < 3) {
                                    localError = "Enter at least 3 characters for a custom username."
                                    shakeCount += 1
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else {
                                    localError = null
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCreateCustom(trimmed, selectedDomain.ifBlank { null })
                                }
                            },
                            enabled = !isCreating,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glass.accentLavender,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("Use Custom")
                        }
                    }
                }
            }
        }
    }
}
