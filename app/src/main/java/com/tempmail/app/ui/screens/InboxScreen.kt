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
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.tempmail.app.util.GhostNotificationHelper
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
import com.tempmail.app.ui.components.CreateAddressDialog
import com.tempmail.app.ui.components.DayNightPillToggle
import com.tempmail.app.ui.components.EmailQrDialog
import com.tempmail.app.ui.components.FloatingBrandBadge
import com.tempmail.app.ui.components.GhostGlassBackground
import com.tempmail.app.ui.components.GhostMascot
import com.tempmail.app.ui.components.GhostMood
import com.tempmail.app.ui.components.GhostNamasteMascot
import com.tempmail.app.ui.components.GhostSplashOverlay
import com.tempmail.app.ui.components.GhostTab
import com.tempmail.app.ui.components.GhostThinkingMascot
import com.tempmail.app.ui.components.GlassBottomNavBar
import com.tempmail.app.ui.components.GlassCard
import com.tempmail.app.ui.components.GlassSnackbarHost
import com.tempmail.app.ui.components.MessageRow
import com.tempmail.app.ui.components.ToastDropBanner
import com.tempmail.app.ui.components.errorShake
import com.tempmail.app.ui.theme.LocalGhostGlass
import com.tempmail.app.ui.viewmodel.InboxUiState
import com.tempmail.app.ui.viewmodel.InboxViewModel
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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by rememberSaveable { mutableStateOf(GhostTab.HOME) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showQrDialog by rememberSaveable { mutableStateOf(false) }
    var showActiveTagDialog by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(uiState.notificationsEnabled) {
        if (uiState.notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GhostNotificationHelper.ensureChannel(context)
        }
    }

    LaunchedEffect(uiState.pendingNotificationMessage) {
        val incoming = uiState.pendingNotificationMessage ?: return@LaunchedEffect
        GhostNotificationHelper.showNewMailNotification(context, incoming)
        viewModel.consumePendingNotification()
    }

    DisposableEffect(lifecycleOwner, uiState.notificationsEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.startAutoRefresh()
                Lifecycle.Event.ON_PAUSE -> {
                    if (!uiState.notificationsEnabled) {
                        viewModel.stopAutoRefresh()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!uiState.notificationsEnabled) {
                viewModel.stopAutoRefresh()
            }
        }
    }

    LaunchedEffect(uiState.statusNotice) {
        val notice = uiState.statusNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.clearStatusNotice()
    }

    val performHaptic: () -> Unit = {
        if (uiState.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val copyAddress: () -> Unit = {
        val address = uiState.account?.address.orEmpty()
        if (address.isNotBlank()) {
            performHaptic()
            clipboardManager.setText(AnnotatedString(address))
            viewModel.notifyEmailCopied()
        }
    }

    val copyText: (String, Boolean) -> Unit = { text, isOtp ->
        performHaptic()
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
            // Permanent Ghost Mail Header — 100% pure branding, zero third-party mentions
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
                }

                DayNightPillToggle(
                    isDark = isDarkTheme,
                    onToggle = onToggleTheme,
                )
            }

            // Non-overlapping Toast Drop banner placed cleanly between header and tab content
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
                modifier = Modifier.padding(bottom = 6.dp),
            )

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
                            onOpenCreateDialog = {
                                performHaptic()
                                viewModel.openCreateDialog()
                            },
                            onShuffleAddress = {
                                performHaptic()
                                viewModel.generateRandomAddress()
                            },
                            onSwitchDomain = {
                                performHaptic()
                                viewModel.switchDomainKeepUsername()
                            },
                            onRefresh = {
                                performHaptic()
                                viewModel.refreshInbox(silent = false)
                            },
                            onExtendBy10Min = {
                                performHaptic()
                                viewModel.extendSessionBy(10)
                            },
                            onToggleTimerPause = {
                                performHaptic()
                                viewModel.toggleTimerPause()
                            },
                            onEditActiveTag = {
                                performHaptic()
                                showActiveTagDialog = true
                            },
                            onDismissError = { viewModel.clearError() },
                        )

                        GhostTab.INBOX -> InboxTabContent(
                            uiState = uiState,
                            onRefresh = {
                                performHaptic()
                                viewModel.refreshInbox(silent = false)
                            },
                            onOpenMessage = { messageId ->
                                performHaptic()
                                viewModel.markMessageLocallySeen(messageId)
                                onOpenMessage(messageId)
                            },
                            onToggleSeen = { messageId ->
                                performHaptic()
                                viewModel.toggleMessageSeen(messageId)
                            },
                            onCopyOtpOrSender = copyText,
                            onDeleteMessage = { messageId ->
                                performHaptic()
                                viewModel.deleteMessage(messageId)
                            },
                            onRetry = { viewModel.initializeInbox() },
                        )

                        GhostTab.HISTORY -> HistoryTabContent(
                            entries = uiState.addressHistory,
                            onRestore = { entry ->
                                performHaptic()
                                viewModel.restoreFromHistory(entry)
                                selectedTab = GhostTab.INBOX
                            },
                            onCopyAddress = { addr ->
                                performHaptic()
                                clipboardManager.setText(AnnotatedString(addr))
                                viewModel.notifyEmailCopied()
                            },
                            onCopyOtp = { otp -> copyText(otp, true) },
                            onUpdateTag = { addr, tag ->
                                performHaptic()
                                viewModel.updateHistoryTag(addr, tag)
                            },
                            onDeleteEntry = { addr ->
                                performHaptic()
                                viewModel.deleteHistoryEntry(addr)
                            },
                            onClearAll = {
                                performHaptic()
                                viewModel.clearAllHistory()
                            },
                        )

                        GhostTab.SETTINGS -> SettingsTabContent(
                            uiState = uiState,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = onToggleTheme,
                            onToggleAutoRefresh = {
                                performHaptic()
                                viewModel.toggleAutoRefresh()
                            },
                            onToggleNotifications = {
                                performHaptic()
                                if (!uiState.notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.toggleNotifications()
                            },
                            onToggleHaptics = {
                                viewModel.toggleHaptics()
                            },
                            onSetPremiumPreview = { enabled ->
                                performHaptic()
                                viewModel.setPremiumPreview(enabled)
                            },
                            onOpenCreateDialog = {
                                performHaptic()
                                viewModel.openCreateDialog()
                            },
                            onShowQrCode = {
                                performHaptic()
                                showQrDialog = true
                            },
                            onBurnAndReset = {
                                performHaptic()
                                viewModel.burnAndResetSession()
                            },
                        )
                    }
                }

                // Frosted pink-glass snackbar pill floating above the bottom bar
                GlassSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // Clean Borderless 4-Tab Bottom Nav Bar (Home | Inbox | History | Pro & Set)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                GlassBottomNavBar(
                    selectedTab = selectedTab,
                    unreadCount = uiState.unreadCount,
                    historyCount = uiState.addressHistory.size,
                    onSelectTab = { selectedTab = it },
                )
            }
        }

        // Single Unified Envelope-Pop Splash Animation (~1.3s)
        if (showSplash) {
            GhostSplashOverlay(
                onFinished = { showSplash = false },
            )
        }
    }

    if (showActiveTagDialog) {
        SiteTagDialog(
            title = "Tag This Email Address",
            initialTag = uiState.activeTag,
            onSave = { tag ->
                viewModel.updateActiveTag(tag)
                showActiveTagDialog = false
            },
            onDismiss = { showActiveTagDialog = false },
        )
    }

    if (showQrDialog && !uiState.account?.address.isNullOrBlank()) {
        EmailQrDialog(
            address = uiState.account!!.address,
            onDismiss = { showQrDialog = false },
        )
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
    onShuffleAddress: () -> Unit,
    onSwitchDomain: () -> Unit,
    onRefresh: () -> Unit,
    onExtendBy10Min: () -> Unit,
    onToggleTimerPause: () -> Unit,
    onEditActiveTag: () -> Unit,
    onDismissError: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        Text("OK", color = glass.accentPink)
                    }
                }
            }
        }

        // Hero Email Glass Card — OTP Lock timer pill in TOP-RIGHT corner (tap to pause/resume)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Active Website/App Tag pill
                    Surface(
                        shape = CircleShape,
                        color = if (uiState.activeTag.isNotBlank()) {
                            glass.accentPink.copy(alpha = 0.2f)
                        } else {
                            glass.glassPill
                        },
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = glass.accentLavender.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onEditActiveTag() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.activeTag.isNotBlank()) Icons.Rounded.Label else Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = if (uiState.activeTag.isNotBlank()) glass.accentPink else glass.accentLavender,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = uiState.activeTag.ifBlank { "Tag site" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.activeTag.isNotBlank()) glass.accentPink else glass.accentLavender,
                                maxLines = 1,
                            )
                        }
                    }

                    // Live auto-resetting countdown timer pill pinned to TOP-RIGHT (tap to Pause/Resume)
                    Surface(
                        shape = CircleShape,
                        color = if (uiState.isTimerPaused) glass.accentLavender.copy(alpha = 0.22f) else glass.otpContainer,
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = (if (uiState.isTimerPaused) glass.accentLavender else glass.accentPink).copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onToggleTimerPause() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.isTimerPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (uiState.isTimerPaused) "Resume timer" else "Pause timer",
                                tint = if (uiState.isTimerPaused) glass.accentLavender else glass.otpContent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (uiState.isTimerPaused) {
                                    "Paused • ${OtpExtractor.formatCountdown(uiState.remainingSessionSeconds)}"
                                } else {
                                    "OTP Lock • ${OtpExtractor.formatCountdown(uiState.remainingSessionSeconds)}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isTimerPaused) glass.accentLavender else glass.otpContent,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Active Email Address Display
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
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onCopyAddress() },
                    )
                }

                // Primary Actions Row — single-line crisp Copy Email button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onCopyAddress,
                        enabled = uiState.account != null,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.accentPink,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.weight(1.22f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Copy Email",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenCreateDialog,
                        enabled = !uiState.isCreatingAccount,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, glass.accentLavender.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(0.95f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = glass.accentLavender,
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Custom",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = glass.accentLavender,
                            maxLines = 1,
                            softWrap = false,
                        )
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

                // Session persistence note + Free +10m Extend button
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
                        text = if (uiState.isTimerPaused) "Timer paused · OTP won't auto-rotate" else "Saves to History for 30m on rotate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = glass.accentPink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onExtendBy10Min() },
                    ) {
                        Text(
                            text = "+10m",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = glass.accentPink,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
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

        // Centered Translucent Glass Welcome Showcase with Looping Namaste Ghost
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GhostNamasteMascot(size = 82.dp)
                Text(
                    text = "WELCOME TO GHOST MAIL",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    color = glass.accentPink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Your private zero-trace inbox is ready. Shuffle or switch domain anytime — previous emails stay saved in History for 30m.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Dedicated Shuffle Address & Switch Domain Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1.15f)
                    .height(50.dp)
                    .clickable(enabled = !uiState.isCreatingAccount) { onShuffleAddress() },
                shape = CircleShape,
                strong = true,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    glass.accentPink.copy(alpha = if (glass.isDark) 0.32f else 0.18f),
                                    glass.accentLavender.copy(alpha = if (glass.isDark) 0.28f else 0.15f),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (uiState.isCreatingAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = glass.accentPink,
                            )
                            Text(
                                text = "Shuffling...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = glass.accentPink,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Shuffle Address",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            GlassCard(
                modifier = Modifier
                    .weight(0.95f)
                    .height(50.dp)
                    .clickable(enabled = !uiState.isCreatingAccount) { onSwitchDomain() },
                shape = CircleShape,
                strong = true,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = glass.accentLavender,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Switch Domain",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            FloatingBrandBadge(
                mood = uiState.ghostMood,
                moodTrigger = uiState.ghostMoodTrigger,
            )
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
        // Centered bold "INBOX" header with animated Thinking Ghost right beside it
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "INBOX",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(10.dp))
            GhostThinkingMascot(size = 44.dp)
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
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
                        GhostThinkingMascot(size = 76.dp)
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
                            color = MaterialTheme.colorScheme.onSurface,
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
                            .padding(horizontal = 32.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GhostThinkingMascot(size = 86.dp)
                        Text(
                            text = "Waiting for incoming mail",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Pull down anytime to scan for new OTPs and messages.",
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
    onToggleNotifications: () -> Unit,
    onToggleHaptics: () -> Unit,
    onSetPremiumPreview: (Boolean) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onShowQrCode: () -> Unit,
    onBurnAndReset: () -> Unit,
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
            color = MaterialTheme.colorScheme.onSurface,
        )

        // Buy Premium Membership Showcase Card (Zero third-party names)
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
                            text = if (uiState.isPremiumPreview) "Preview Active • Extended Session Unlocked" else "Buy Premium Membership",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProFeatureLine("Extended 30-minute OTP session lock")
                    ProFeatureLine("Priority multi-route delivery & ultra-fast sync")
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
                        text = if (uiState.isPremiumPreview) "Pro Preview Active" else "Try Pro Preview",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Preferences Card (Night Berry Glass, Auto-Refresh Inbox, Haptic Feedback)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            strong = true,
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = glass.accentLavender,
                        )
                        Column {
                            Text(
                                text = "Night Berry Glass",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Toggle rose light / berry dark glass theme",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleTheme() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = glass.accentPink,
                        ),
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = glass.accentPink,
                        )
                        Column {
                            Text(
                                text = "Auto-Refresh Inbox",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Poll every 5s for instant OTP codes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.autoRefreshEnabled,
                        onCheckedChange = { onToggleAutoRefresh() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = glass.accentLavender,
                        ),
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = glass.accentPink,
                        )
                        Column {
                            Text(
                                text = "Haptic Feedback",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Subtle tactile taps on actions & gestures",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.hapticsEnabled,
                        onCheckedChange = { onToggleHaptics() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = glass.accentPink,
                        ),
                    )
                }
            }
        }

        // Utility Actions Card (Custom Address, Show Email QR Code, Burn & Reset Session)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            strong = true,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Session Utilities",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenCreateDialog,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, glass.accentLavender.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = glass.accentLavender,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Custom Address",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = onShowQrCode,
                        enabled = !uiState.account?.address.isNullOrBlank(),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, glass.accentPink.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = glass.accentPink,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Show Email QR",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Button(
                    onClick = onBurnAndReset,
                    enabled = !uiState.isCreatingAccount,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.88f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Burn & Reset Session",
                        fontWeight = FontWeight.Bold,
                    )
                }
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
