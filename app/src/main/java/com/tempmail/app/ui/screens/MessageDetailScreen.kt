package com.tempmail.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tempmail.app.model.MessageAttachment
import com.tempmail.app.model.MessageDetail
import com.tempmail.app.ui.components.GhostGlassBackground
import com.tempmail.app.ui.components.GhostMascot
import com.tempmail.app.ui.components.GhostMood
import com.tempmail.app.ui.components.GlassCard
import com.tempmail.app.ui.components.GlassSnackbarHost
import com.tempmail.app.ui.components.HtmlEmailView
import com.tempmail.app.ui.components.SenderAvatar
import com.tempmail.app.ui.theme.LocalGhostGlass
import com.tempmail.app.ui.viewmodel.MessageDetailViewModel
import com.tempmail.app.ui.viewmodel.MessageViewMode
import com.tempmail.app.util.FormatUtils
import com.tempmail.app.util.OtpExtractor
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun MessageDetailScreen(
    viewModel: MessageDetailViewModel,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalGhostGlass.current
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) {
            onDeleted()
        }
    }

    LaunchedEffect(uiState.noticeMessage) {
        val notice = uiState.noticeMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.clearNotice()
    }

    val openAttachment: (MessageAttachment) -> Unit = { attachment ->
        val cacheDir = File(context.cacheDir, "attachments")
        viewModel.downloadAttachment(attachment, cacheDir) { file ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, attachment.contentType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(Intent.createChooser(intent, attachment.filename))
            } catch (_: ActivityNotFoundException) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("No app found to open ${attachment.filename}")
                }
            }
        }
    }

    GhostGlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Glass Top Bar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(22.dp),
                strong = true,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to inbox",
                        )
                    }
                    GhostMascot(
                        size = 26.dp,
                        mood = when {
                            uiState.isLoading -> GhostMood.SCANNING
                            uiState.errorMessage != null -> GhostMood.SAD
                            else -> GhostMood.IDLE
                        },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Message",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    val message = uiState.message
                    if (message != null) {
                        IconButton(onClick = { viewModel.toggleSeenStatus() }) {
                            Icon(
                                imageVector = if (message.seen) {
                                    Icons.Rounded.MarkEmailUnread
                                } else {
                                    Icons.Rounded.MarkEmailRead
                                },
                                contentDescription = if (message.seen) "Mark unread" else "Mark read",
                                tint = glass.accentLavender,
                            )
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            enabled = !uiState.isDeleting,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.isLoading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            GhostMascot(size = 76.dp, mood = GhostMood.SCANNING)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Opening Ghost message...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    uiState.errorMessage != null && uiState.message == null -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            GhostMascot(size = 72.dp, mood = GhostMood.SAD)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { viewModel.loadMessage() }, shape = CircleShape) {
                                Text("Try Again")
                            }
                        }
                    }

                    uiState.message != null -> {
                        val message = uiState.message!!
                        val readableBody = remember(message.textBody, message.htmlBody) {
                            val fromText = message.textBody
                                .replace(Regex("""<pre\b[^>]*>\s*</pre>""", RegexOption.IGNORE_CASE), "")
                                .trim()
                            val candidate = if (fromText.isNotBlank()) fromText else message.htmlBody
                            if (candidate.contains("<") && candidate.contains(">")) {
                                HtmlCompat.fromHtml(candidate, HtmlCompat.FROM_HTML_MODE_LEGACY)
                                    .toString()
                                    .replace('\u00A0', ' ')
                                    .replace(Regex("\n{3,}"), "\n\n")
                                    .trim()
                            } else {
                                candidate.trim()
                            }
                        }
                        val otpCode = remember(message.subject, readableBody) {
                            OtpExtractor.extractOtp(message.subject, readableBody)
                        }
                        val verifyLink = remember(readableBody, message.htmlBody) {
                            OtpExtractor.extractVerificationLink(readableBody, message.htmlBody)
                        }
                        val uriHandler = LocalUriHandler.current
                        val linkifiedBody = remember(readableBody, glass.accentPink) {
                            val display = readableBody.ifBlank { "(This message has no readable content.)" }
                            val urls = OtpExtractor.extractUrls(display)
                            buildAnnotatedString {
                                append(display)
                                urls.forEach { url ->
                                    var searchFrom = 0
                                    while (true) {
                                        val start = display.indexOf(url, searchFrom)
                                        if (start < 0) break
                                        addLink(
                                            url = LinkAnnotation.Url(
                                                url = url,
                                                styles = TextLinkStyles(
                                                    style = SpanStyle(
                                                        color = glass.accentPink,
                                                        fontWeight = FontWeight.SemiBold,
                                                        textDecoration = TextDecoration.Underline,
                                                    ),
                                                ),
                                            ),
                                            start = start,
                                            end = start + url.length,
                                        )
                                        searchFrom = start + url.length
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // Auto-OTP Detection Card
                            if (otpCode != null) {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    strong = true,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = glass.accentPink,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column {
                                                Text(
                                                    text = "OTP CODE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = glass.accentPink,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = otpCode,
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 2.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                clipboardManager.setText(AnnotatedString(otpCode))
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("OTP $otpCode copied")
                                                }
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = glass.accentPink,
                                                contentColor = Color.White,
                                            ),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy OTP: $otpCode", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            // Verification Link Quick Action Pill
                            if (verifyLink != null) {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    strong = true,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            tint = glass.accentLavender,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "LINK DETECTED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glass.accentLavender,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = verifyLink,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                runCatching { uriHandler.openUri(verifyLink) }
                                                    .onFailure {
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar("Unable to open link")
                                                        }
                                                    }
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = glass.accentLavender,
                                                contentColor = Color.White,
                                            ),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.OpenInBrowser,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Verify", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            MessageHeaderCard(
                                message = message,
                                downloadingAttachmentId = uiState.downloadingAttachmentId,
                                onOpenAttachment = openAttachment,
                            )

                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                shape = RoundedCornerShape(22.dp),
                                strong = true,
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = linkifiedBody,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                GlassSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = glass.glassSurfaceStrong,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete email?") },
            text = { Text("This will permanently remove the message from your Ghost inbox.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteMessage()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageHeaderCard(
    message: MessageDetail,
    downloadingAttachmentId: String?,
    onOpenAttachment: (MessageAttachment) -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        strong = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            SelectionContainer {
                Text(
                    text = message.subject,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SenderAvatar(
                    name = message.from.name,
                    address = message.from.address,
                    sizeDp = 40,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.from.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    SelectionContainer {
                        Text(
                            text = message.from.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val recipientText = message.to.joinToString(", ") { it.address }.ifBlank { "Me" }
            Text(
                text = "To: $recipientText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(FormatUtils.formatFullDateTime(message.createdAt))
                    if (message.sizeBytes > 0) {
                        append(" · ")
                        append(FormatUtils.formatFileSize(message.sizeBytes))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (message.attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    message.attachments.forEach { attachment ->
                        val isDownloading = downloadingAttachmentId == attachment.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = downloadingAttachmentId == null) {
                                    onOpenAttachment(attachment)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = attachment.filename,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
