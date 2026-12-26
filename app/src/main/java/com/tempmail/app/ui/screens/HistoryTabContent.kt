package com.tempmail.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tempmail.app.model.AddressHistoryEntry
import com.tempmail.app.ui.components.GhostMascot
import com.tempmail.app.ui.components.GhostMood
import com.tempmail.app.ui.components.GlassCard
import com.tempmail.app.ui.theme.LocalGhostGlass
import com.tempmail.app.util.OtpExtractor
import kotlinx.coroutines.delay

@Composable
fun HistoryTabContent(
    entries: List<AddressHistoryEntry>,
    onRestore: (AddressHistoryEntry) -> Unit,
    onCopyAddress: (String) -> Unit,
    onCopyOtp: (String) -> Unit,
    onUpdateTag: (address: String, tag: String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var editingTagEntry by remember { mutableStateOf<AddressHistoryEntry?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Centered Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.width(64.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "HISTORY",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = glass.accentPink,
                    modifier = Modifier.size(24.dp),
                )
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = glass.accentLavender,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Clear",
                        color = glass.accentLavender,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(64.dp))
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GhostMascot(size = 82.dp, mood = GhostMood.IDLE)
                    Text(
                        text = "No recent addresses yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Whenever you shuffle, switch domain, or the timer resets, your previous email & OTPs stay saved here for 30 minutes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items = entries, key = { it.address }) { entry ->
                    val remainingSec = ((entry.expiresAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
                    HistoryEntryCard(
                        entry = entry,
                        remainingSeconds = remainingSec,
                        onRestore = { onRestore(entry) },
                        onCopyAddress = { onCopyAddress(entry.address) },
                        onCopyOtp = onCopyOtp,
                        onEditTag = { editingTagEntry = entry },
                        onDelete = { onDeleteEntry(entry.address) },
                    )
                }
                item { Spacer(modifier = Modifier.height(10.dp)) }
            }
        }
    }

    editingTagEntry?.let { entry ->
        SiteTagDialog(
            title = "Label Website / App",
            initialTag = entry.tag,
            onSave = { tag ->
                onUpdateTag(entry.address, tag)
                editingTagEntry = null
            },
            onDismiss = { editingTagEntry = null },
        )
    }
}

@Composable
private fun HistoryEntryCard(
    entry: AddressHistoryEntry,
    remainingSeconds: Long,
    onRestore: () -> Unit,
    onCopyAddress: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onEditTag: () -> Unit,
    onDelete: () -> Unit,
) {
    val glass = LocalGhostGlass.current

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        strong = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Row: Site Tag + Expiry Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (entry.tag.isNotBlank()) {
                        glass.accentPink.copy(alpha = 0.22f)
                    } else {
                        glass.glassPill
                    },
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (entry.tag.isNotBlank()) {
                            glass.accentPink.copy(alpha = 0.55f)
                        } else {
                            glass.accentLavender.copy(alpha = 0.35f)
                        },
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onEditTag() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (entry.tag.isNotBlank()) Icons.Rounded.Label else Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = if (entry.tag.isNotBlank()) glass.accentPink else glass.accentLavender,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = entry.tag.ifBlank { "Tag site/app" },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.tag.isNotBlank()) glass.accentPink else glass.accentLavender,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = glass.otpContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = glass.otpContent,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "${OtpExtractor.formatCountdown(remainingSeconds)} left",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = glass.otpContent,
                        )
                    }
                }
            }

            // Address
            Text(
                text = entry.address,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onCopyAddress() },
            )

            // Saved Messages / OTPs Preview
            if (entry.messages.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    entry.messages.take(3).forEach { msg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (glass.isDark) Color(0x4016091B) else Color(0x66FFFFFF),
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = msg.fromName.ifBlank { msg.fromAddress },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = msg.preview.ifBlank { msg.subject },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!msg.otpCode.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = glass.accentPink.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onCopyOtp(msg.otpCode) },
                                ) {
                                    Text(
                                        text = "OTP ${msg.otpCode}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = glass.accentPink,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "No mails received before switching",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRestore,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.accentPink,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Restore", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onCopyAddress,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, glass.accentLavender.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = glass.accentLavender,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Copy", fontWeight = FontWeight.Bold, color = glass.accentLavender, maxLines = 1)
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove from history",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun SiteTagDialog(
    title: String,
    initialTag: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    var text by remember(initialTag) { mutableStateOf(initialTag) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (glass.isDark) Color(0xF52A1430) else Color(0xFAFFF6FB),
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(24) },
                label = { Text("Website or App name") },
                placeholder = { Text("e.g. Discord, Steam, Canva") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.accentPink,
                    contentColor = Color.White,
                ),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
