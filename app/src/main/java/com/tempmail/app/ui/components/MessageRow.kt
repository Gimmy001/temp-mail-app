package com.tempmail.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.ui.theme.AvatarPalette
import com.tempmail.app.ui.theme.LocalGhostGlass
import com.tempmail.app.util.FormatUtils
import com.tempmail.app.util.OtpExtractor
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MessageRow(
    message: MessageSummary,
    onClick: () -> Unit,
    onToggleSeen: () -> Unit,
    onCopyOtpOrSender: (text: String, isOtp: Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    scrollTiltDegrees: Float = 0f,
) {
    val glass = LocalGhostGlass.current
    val haptics = LocalHapticFeedback.current
    val isUnread = !message.seen
    val detectedOtp = remember(message.subject, message.intro) {
        OtpExtractor.extractOtp(message.subject, message.intro)
    }
    var showMenu by remember { mutableStateOf(false) }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.EndToStart -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                    true
                }

                SwipeToDismissBoxValue.StartToEnd -> {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (detectedOtp != null) {
                        onCopyOtpOrSender(detectedOtp, true)
                    } else {
                        onCopyOtpOrSender(message.from.address.ifBlank { message.subject }, false)
                    }
                    false
                }

                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationX = scrollTiltDegrees
                rotationZ = (scrollTiltDegrees * 0.14f).coerceIn(-2f, 2f)
                cameraDistance = 12f * density
            },
    ) {
        SwipeToDismissBox(
            state = dismissState,
            backgroundContent = {
                val direction = dismissState.dismissDirection
                val bgColor by animateColorAsState(
                    targetValue = when (direction) {
                        SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        SwipeToDismissBoxValue.StartToEnd -> glass.accentPink.copy(alpha = 0.85f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "swipe_bg",
                )
                val align = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(bgColor)
                        .padding(horizontal = 20.dp),
                    contentAlignment = align,
                ) {
                    when (direction) {
                        SwipeToDismissBoxValue.StartToEnd -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = Color.White,
                                )
                                Text(
                                    text = if (detectedOtp != null) "Copy OTP" else "Copy",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        SwipeToDismissBoxValue.EndToStart -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Delete",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = Color.White,
                                )
                            }
                        }

                        else -> Unit
                    }
                }
            },
            content = {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClick()
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showMenu = true
                            },
                        ),
                    shape = RoundedCornerShape(20.dp),
                    strong = isUnread,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Animated Read/Unread checkbox
                        AnimatedSeenCheckbox(
                            isUnread = isUnread,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSeen()
                            },
                            modifier = Modifier.padding(top = 10.dp),
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        SenderAvatar(
                            name = message.from.name,
                            address = message.from.address,
                            sizeDp = 42,
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = message.from.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = FormatUtils.formatRelativeTime(message.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUnread) glass.accentPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = message.subject,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (message.hasAttachments) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = "Has attachments",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }

                            if (message.intro.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = message.intro,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (detectedOtp != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = glass.otpContainer,
                                    border = BorderStroke(0.8.dp, glass.accentPink.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCopyOtpOrSender(detectedOtp, true)
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy OTP",
                                            tint = glass.otpContent,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "Copy OTP: $detectedOtp",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = glass.otpContent,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        if (detectedOtp != null) {
                            DropdownMenuItem(
                                text = { Text("Copy OTP ($detectedOtp)") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                },
                                onClick = {
                                    showMenu = false
                                    onCopyOtpOrSender(detectedOtp, true)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Copy sender address") },
                            leadingIcon = {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                onCopyOtpOrSender(message.from.address.ifBlank { message.subject }, false)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (isUnread) "Mark as read" else "Mark as unread") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isUnread) Icons.Rounded.MarkEmailRead else Icons.Rounded.MarkEmailUnread,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showMenu = false
                                onToggleSeen()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Delete",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun AnimatedSeenCheckbox(
    isUnread: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGhostGlass.current
    val bgColor by animateColorAsState(
        targetValue = if (isUnread) glass.accentPink else Color.Transparent,
        animationSpec = tween(220),
        label = "seen_box_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isUnread) glass.accentPink else MaterialTheme.colorScheme.outline,
        animationSpec = tween(220),
        label = "seen_box_border",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (isUnread) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "seen_check_scale",
    )

    Box(
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        if (!isUnread) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Read",
                tint = glass.accentLavender,
                modifier = Modifier
                    .size(13.dp)
                    .scale(checkScale),
            )
        }
    }
}

@Composable
fun SenderAvatar(
    name: String,
    address: String,
    sizeDp: Int = 40,
) {
    val initials = FormatUtils.senderInitials(name, address)
    val colorIndex = abs((address.ifEmpty { name }).hashCode()) % AvatarPalette.size
    val color = AvatarPalette[colorIndex]

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(width = 1.dp, color = color.copy(alpha = 0.35f), shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = color,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
    }
}
