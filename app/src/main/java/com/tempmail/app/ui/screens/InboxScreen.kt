package com.tempmail.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.ui.components.CreateAddressDialog
import com.tempmail.app.ui.components.DayNightPillToggle
import com.tempmail.app.ui.components.FloatingBrandBadge
import com.tempmail.app.ui.components.GhostGlassBackground
import com.tempmail.app.ui.components.GhostMascot
import com.tempmail.app.ui.components.GhostMood
import com.tempmail.app.ui.components.GhostSplashOverlay
import com.tempmail.app.ui.components.GhostTab
import com.tempmail.app.ui.components.GlassBottomNavBar
import com.tempmail.app.ui.components.GlassCard
import com.tempmail.app.ui.components.MessageRow
import com.tempmail.app.ui.components.ToastDropBanner
import com.tempmail.app.ui.components.errorShake
import com.tempmail.app.ui.theme.LocalGhostGlass
import com.tempmail.app.ui.viewmodel.InboxUiState
import com.tempmail.app.ui.viewmodel.InboxViewModel
import com.tempmail.app.util.FormatUtils
import com.tempmail.app.util.OtpExtractor

@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenMessage: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalGhostGlass.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by rememberSaveable { mutableStateOf(GhostTab.HOME) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.startAutoRefresh()
                Lifecycle.Event.ON_PAUSE -> viewModel.stopAutoRefresh()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopAutoRefresh()
        }
    }

    LaunchedEffect(uiState.statusNotice) {
        val notice = uiState.statusNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.clearStatusNotice()
    }

    val copyAddress: () -> Unit = {
        val address = uiState.account?.address.orEmpty()
        if (address.isNotBlank()) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            clipboardManager.setText(AnnotatedString(address))
            viewModel.notifyEmailCopied()
        }
    }

    val copyText: (String, Boolean) -> Unit = { text, isOtp ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        clipboardManager.setText(AnnotatedString(text))
        if (isOtp) {
            viewModel.notifyOtpCopied(text)
        } else {
            viewModel.notifyEmailCopied()
        }
    }

    GhostGlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Permanent Ghost Mail Header with Vector Mailbox + Reactive Ghost + Day/Night Pill Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(glass.accentPink, glass.accentLavender),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailRead,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    GhostMascot(
                        size = 34.dp,
                        mood = uiState.ghostMood,
                        moodTrigger = uiState.ghostMoodTrigger,
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "GHOST ",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = glass.accentPink,
                            )
                            Text(
                                text = "MAIL",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = glass.accentLavender,
                            )
                        }
                        Text(
                            text = uiState.account?.provider?.displayName?.let { "via $it" } ?: "Glass Inbox",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                DayNightPillToggle(
                    isDark = isDarkTheme,
                    onToggle = onToggleTheme,
                )
            }

            // Tab Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    },
                    label = "tab_content",
                ) { tab ->
                    when (tab) {
                        GhostTab.HOME -> HomeTabContent(
                            uiState = uiState,
                            onCopyAddress = copyAddress,
                            onCopyOtp = { otp -> copyText(otp, true) },
                            onOpenCreateDialog = { viewModel.openCreateDialog() },
                            onRandomAddress = { viewModel.generateRandomAddress() },
                            onRefresh = { viewModel.refreshInbox(silent = false) },
                            onExtendSession = { minutes -> viewModel.extendSession(minutes) },
                            onUpgradeClick = { selectedTab = GhostTab.SETTINGS },
                            onOpenInbox = { selectedTab = GhostTab.INBOX },
                            onOpenMessage = { messageId ->
                                viewModel.markMessageLocallySeen(messageId)
                                onOpenMessage(messageId)
                            },
                            onDismissError = { viewModel.clearError() },
                        )

                        GhostTab.INBOX -> InboxTabContent(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshInbox(silent = false) },
                            onOpenMessage = { messageId ->
                                viewModel.markMessageLocallySeen(messageId)
                                onOpenMessage(messageId)
                            },
                            onToggleSeen = { messageId -> viewModel.toggleMessageSeen(messageId) },
                            onCopyOtpOrSender = copyText,
                            onDeleteMessage = { messageId -> viewModel.deleteMessage(messageId) },
                            onRetry = { viewModel.initializeInbox() },
                        )

                        GhostTab.SETTINGS -> SettingsTabContent(
                            uiState = uiState,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = onToggleTheme,
                            onToggleAutoRefresh = { viewModel.toggleAutoRefresh() },
                            onSetPremiumPreview = { enabled -> viewModel.setPremiumPreview(enabled) },
                            onOpenCreateDialog = { viewModel.openCreateDialog() },
                            onRefresh = { viewModel.refreshInbox(silent = false) },
                        )
                    }
                }

                // Snackbar host floating above the bottom bar
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // Floating "Powered by Ghost Mail" pink-glass pill badge + Glass Bottom Nav Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FloatingBrandBadge(
                    mood = uiState.ghostMood,
                    moodTrigger = uiState.ghostMoodTrigger,
                )
                GlassBottomNavBar(
                    selectedTab = selectedTab,
                    unreadCount = uiState.unreadCount,
                    onSelectTab = { selectedTab = it },
                )
            }
        }

        // Top animated Toast Drop notification banner when a new email arrives
        val toastMsg = uiState.newEmailToast
        val toastOtp = remember(toastMsg?.id, toastMsg?.subject, toastMsg?.intro) {
            toastMsg?.let { OtpExtractor.extractOtp(it.subject, it.intro) }
        }
        ToastDropBanner(
            visible = toastMsg != null,
            senderName = toastMsg?.from?.displayName.orEmpty(),
            subject = toastMsg?.subject.orEmpty(),
            otpCode = toastOtp,
            onOpen = {
                toastMsg?.let { msg ->
                    viewModel.dismissNewEmailToast()
                    viewModel.markMessageLocallySeen(msg.id)
                    onOpenMessage(msg.id)
                }
            },
            onCopyOtp = { otp ->
                copyText(otp, true)
                viewModel.dismissNewEmailToast()
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        )

        // Splash-to-Header Morph Overlay
        if (showSplash) {
            GhostSplashOverlay(
                onFinished = { showSplash = false },
            )
        }
    }

    if (uiState.showCreateDialog) {
        CreateAddressDialog(
            domains = uiState.domains,
            isLoadingDomains = uiState.isLoadingDomains,
            isCreating = uiState.isCreatingAccount,
            errorMessage = uiState.dialogErrorMessage,
            hasExistingMessages = uiState.messages.isNotEmpty(),
            onGenerateRandom = { viewModel.generateRandomAddress() },
            onCreateCustom = { localPart, domain -> viewModel.createCustomAddress(localPart, domain) },
            onDismiss = { viewModel.dismissCreateDialog() },
        )
    }
}

@Composable
private fun HomeTabContent(
    uiState: InboxUiState,
    onCopyAddress: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onRandomAddress: () -> Unit,
    onRefresh: () -> Unit,
    onExtendSession: (Int) -> Unit,
    onUpgradeClick: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenMessage: (String) -> Unit,
    onDismissError: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Error banner with horizontal shake
        AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .errorShake(uiState.errorShakeTrigger),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissError) {
                        Text("OK")
                    }
                }
            }
        }

        // Hero Glass Banner with Active Address + 10m/30m OTP Lock Timer Pill
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Live countdown timer pill
                    val isExpired = uiState.isSessionExpired
                    Surface(
                        shape = CircleShape,
                        color = if (isExpired) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            glass.otpContainer
                        },
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = if (isExpired) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            } else {
                                glass.accentPink.copy(alpha = 0.4f)
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockClock,
                                contentDescription = null,
                                tint = if (isExpired) MaterialTheme.colorScheme.error else glass.otpContent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isExpired) {
                                    "Session Expired"
                                } else {
                                    "OTP Lock · ${OtpExtractor.formatCountdown(uiState.remainingSessionSeconds)}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isExpired) MaterialTheme.colorScheme.error else glass.otpContent,
                            )
                        }
                    }

                    // Extend / Pro toggle pill
                    Surface(
                        shape = CircleShape,
                        color = glass.accentLavender.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                if (uiState.isPremiumPreview || uiState.sessionDurationMinutes >= 30) {
                                    onExtendSession(30)
                                } else {
                                    onUpgradeClick()
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = glass.accentLavender,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (uiState.isPremiumPreview) "Extend 30m" else "30m Pro",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = glass.accentLavender,
                            )
                        }
                    }
                }

                // Active Email Address Display
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "YOUR DISPOSABLE ADDRESS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.8.sp,
                    )
                    if (uiState.account == null && uiState.isInitializing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = glass.accentPink,
                            )
                            Text(
                                text = "Summoning Ghost address...",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = uiState.account?.address ?: "Tap New to create",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onCopyAddress() },
                        )
                    }
                }

                // Primary Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onCopyAddress,
                        enabled = uiState.account != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.accentPink,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Email", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onOpenCreateDialog,
                        enabled = !uiState.isCreatingAccount,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, glass.accentLavender.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = glass.accentLavender,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New", fontWeight = FontWeight.Bold, color = glass.accentLavender)
                    }

                    IconButton(
                        onClick = onRefresh,
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.glassPill),
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = glass.accentPink,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh inbox",
                                tint = glass.accentPink,
                            )
                        }
                    }
                }

                // Session persistence note
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = glass.accentLavender,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Locked safely while you switch apps for OTPs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "Extend",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = glass.accentPink,
                        modifier = Modifier.clickable { onExtendSession(uiState.sessionDurationMinutes) },
                    )
                }
            }
        }

        // Auto-OTP Detection Spotlight Card
        val latestOtp = uiState.latestOtp
        AnimatedVisibility(visible = latestOtp != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                strong = true,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.otpContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = glass.accentPink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "OTP DETECTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentPink,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = latestOtp.orEmpty(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 3.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Button(
                        onClick = { latestOtp?.let(onCopyOtp) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.accentLavender,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy OTP", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Quick Stats Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenInbox() },
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = uiState.unreadCount.toString(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = glass.accentPink,
                    )
                    Text(
                        text = "Unread emails",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenInbox() },
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = uiState.messages.size.toString(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = glass.accentLavender,
                    )
                    Text(
                        text = "Total messages",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Recent Messages Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Recent mail",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (uiState.messages.isNotEmpty()) {
                TextButton(onClick = onOpenInbox) {
                    Text("View all", color = glass.accentPink, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (uiState.messages.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    GhostMascot(
                        size = 58.dp,
                        mood = if (uiState.isRefreshing) GhostMood.SCANNING else GhostMood.IDLE,
                        moodTrigger = uiState.ghostMoodTrigger,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Waiting for incoming emails",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "OTPs and verification links appear here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRandomAddress,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, glass.accentPink.copy(alpha = 0.4f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = glass.accentPink,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle Address", color = glass.accentPink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            uiState.messages.take(2).forEach { msg ->
                RecentMessagePreviewCard(
                    message = msg,
                    onClick = { onOpenMessage(msg.id) },
                    onCopyOtp = onCopyOtp,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun RecentMessagePreviewCard(
    message: MessageSummary,
    onClick: () -> Unit,
    onCopyOtp: (String) -> Unit,
) {
    val glass = LocalGhostGlass.current
    val otp = remember(message.subject, message.intro) {
        OtpExtractor.extractOtp(message.subject, message.intro)
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        strong = !message.seen,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(glass.accentPink.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MailOutline,
                    contentDescription = null,
                    tint = glass.accentPink,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.from.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (!message.seen) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = message.subject,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (otp != null) {
                Surface(
                    shape = CircleShape,
                    color = glass.otpContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onCopyOtp(otp) },
                ) {
                    Text(
                        text = otp,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = glass.otpContent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            } else {
                Text(
                    text = FormatUtils.formatRelativeTime(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxTabContent(
    uiState: InboxUiState,
    onRefresh: () -> Unit,
    onOpenMessage: (String) -> Unit,
    onToggleSeen: (String) -> Unit,
    onCopyOtpOrSender: (String, Boolean) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    val listState = rememberLazyListState()
    val pullState = rememberPullToRefreshState()

    // Subtle velocity-based skew/tilt while scrolling
    val rawTilt by remember {
        derivedStateOf {
            if (!listState.isScrollInProgress) 0f
            else {
                val offset = listState.firstVisibleItemScrollOffset
                ((offset % 120) / 120f - 0.5f) * 6f
            }
        }
    }
    val scrollTilt by animateFloatAsState(
        targetValue = rawTilt,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 260f),
        label = "scroll_tilt",
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Inbox",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (uiState.unreadCount > 0) {
                        "${uiState.unreadCount} unread · Swipe to copy or delete"
                    } else {
                        "Swipe right to copy · left to delete · hold for menu"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            uiState.lastUpdatedMillis?.let { ts ->
                Text(
                    text = FormatUtils.formatLastUpdated(ts),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentPink,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            indicator = {
                if (uiState.isRefreshing || pullState.distanceFraction > 0.1f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .clip(CircleShape)
                            .background(glass.glassSurfaceStrong)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GhostMascot(
                                size = 24.dp,
                                mood = GhostMood.SCANNING,
                                moodTrigger = uiState.ghostMoodTrigger,
                            )
                            Text(
                                text = if (uiState.isRefreshing) "Scanning..." else "Pull to scan",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentPink,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            },
        ) {
            when {
                uiState.isInitializing && uiState.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GhostMascot(size = 76.dp, mood = GhostMood.SCANNING)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Checking your Ghost inbox...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                uiState.errorMessage != null && uiState.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .errorShake(uiState.errorShakeTrigger),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GhostMascot(size = 76.dp, mood = GhostMood.SAD, moodTrigger = uiState.errorShakeTrigger)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(onClick = onRetry, shape = CircleShape) {
                            Text("Try Again")
                        }
                    }
                }

                uiState.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .verticalScroll(rememberScrollState())
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GhostMascot(size = 86.dp, mood = GhostMood.IDLE)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Your inbox is ghostly quiet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pull down to scan or wait for auto-refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(items = uiState.messages, key = { it.id }) { message ->
                            MessageRow(
                                message = message,
                                scrollTiltDegrees = scrollTilt,
                                onClick = { onOpenMessage(message.id) },
                                onToggleSeen = { onToggleSeen(message.id) },
                                onCopyOtpOrSender = onCopyOtpOrSender,
                                onDelete = { onDeleteMessage(message.id) },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    uiState: InboxUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onToggleAutoRefresh: () -> Unit,
    onSetPremiumPreview: (Boolean) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onRefresh: () -> Unit,
) {
    val glass = LocalGhostGlass.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Settings & Pro",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        // Buy Premium Membership Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(glass.proGradientStart, glass.proGradientEnd),
                    ),
                )
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                    Column {
                        Text(
                            text = "Ghost Mail Pro",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = if (uiState.isPremiumPreview) "Preview Active · 30m OTP Lock Unlocked" else "Unlock 30m OTP Lock & VIP Domains",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProFeatureLine("Extended 30-minute OTP session lock")
                    ProFeatureLine("Priority routing across Mail.tm, Guerrilla & Maildrop")
                    ProFeatureLine("Custom Ghost handles & instant OTP banners")
                    ProFeatureLine("Exclusive dual-tone Rose & Berry glass themes")
                }

                Button(
                    onClick = { onSetPremiumPreview(!uiState.isPremiumPreview) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = glass.proGradientStart,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isPremiumPreview) "Pro Preview Active (Tap for Free 10m)" else "Try Pro Preview (30m Lock)",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Session Lock Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockClock,
                            contentDescription = null,
                            tint = glass.accentPink,
                        )
                        Column {
                            Text(
                                text = "OTP Session Lock",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Current timer: ${OtpExtractor.formatCountdown(uiState.remainingSessionSeconds)} (${uiState.sessionDurationMinutes}m mode)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSetPremiumPreview(false) },
                        shape = CircleShape,
                        border = BorderStroke(
                            width = if (!uiState.isPremiumPreview) 1.6.dp else 1.dp,
                            color = if (!uiState.isPremiumPreview) glass.accentPink else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "10 min (Free)",
                            color = if (!uiState.isPremiumPreview) glass.accentPink else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedButton(
                        onClick = { onSetPremiumPreview(true) },
                        shape = CircleShape,
                        border = BorderStroke(
                            width = if (uiState.isPremiumPreview) 1.6.dp else 1.dp,
                            color = if (uiState.isPremiumPreview) glass.accentLavender else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "30 min (Pro)",
                            color = if (uiState.isPremiumPreview) glass.accentLavender else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Preferences Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = glass.accentLavender,
                        )
                        Column {
                            Text("Night Berry Glass", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Toggle soft rose light / berry obsidian dark", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleTheme() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = glass.accentPink),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = glass.accentPink,
                        )
                        Column {
                            Text("Auto-Refresh Inbox", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Poll every 15s for instant OTP codes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = uiState.autoRefreshEnabled,
                        onCheckedChange = { onToggleAutoRefresh() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = glass.accentLavender),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenCreateDialog,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Custom Address")
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Sync Now")
                    }
                }
            }
        }

        // Provider Status Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Active Mail Engine",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Provider: ${uiState.account?.provider?.displayName ?: "Initializing"} · Automatic fallback enabled across mail.tm, Guerrilla Mail, and Maildrop.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun ProFeatureLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.95f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.95f),
        )
    }
}
