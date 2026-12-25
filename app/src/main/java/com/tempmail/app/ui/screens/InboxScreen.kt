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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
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
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by rememberSaveable { mutableStateOf(GhostTab.HOME) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showQrDialog by rememberSaveable { mutableStateOf(false) }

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
                            text = "Zero-Trace Glass Inbox",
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
                            onOpenCreateDialog = {
                                performHaptic()
                                viewModel.openCreateDialog()
                            },
                            onShuffleAddress = {
                                performHaptic()
                                viewModel.generateRandomAddress()
                            },
                            onRefresh = {
                                performHaptic()
                                viewModel.refreshInbox(silent = false)
                            },
                            onExtendSession = { minutes ->
                                performHaptic()
                                viewModel.extendSession(minutes)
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

                        GhostTab.SETTINGS -> SettingsTabContent(
                            uiState = uiState,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = onToggleTheme,
                            onToggleAutoRefresh = {
                                performHaptic()
                                viewModel.toggleAutoRefresh()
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

            // Floating "Powered by Ghost Mail" pink-glass pill badge + Clean Borderless Bottom Nav Bar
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

        // Single Unified Envelope-Pop Splash Animation (~1.3s)
        if (showSplash) {
            GhostSplashOverlay(
                onFinished = { showSplash = false },
            )
        }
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
    onRefresh: () -> Unit,
    onExtendSession: (Int) -> Unit,
    onDismissError: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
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

        // Hero Email Glass Card — OTP Lock timer pill in TOP-RIGHT corner, no "30m Pro" pill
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
                    Text(
                        text = "YOUR DISPOSABLE ADDRESS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.8.sp,
                    )

                    // Live auto-resetting countdown timer pill pinned to TOP-RIGHT
                    Surface(
                        shape = CircleShape,
                        color = glass.otpContainer,
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = glass.accentPink.copy(alpha = 0.45f),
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
                                tint = glass.otpContent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "OTP Lock • ${OtpExtractor.formatCountdown(uiState.remainingSessionSeconds)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = glass.otpContent,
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
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onCopyAddress() },
                    )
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
                        border = BorderStroke(1.dp, glass.accentLavender.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = glass.accentLavender,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Custom", fontWeight = FontWeight.Bold, color = glass.accentLavender)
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
                        text = "Auto-rotates cleanly when timer reaches 00:00",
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

        // Centered Translucent Glass Welcome Showcase with Looping Namaste Ghost
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GhostNamasteMascot(size = 96.dp)
                Text(
                    text = "WELCOME TO GHOST MAIL",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    color = glass.accentPink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Your private zero-trace inbox is ready. Tap Shuffle below anytime for a fresh address and domain.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Dedicated Well-Spaced Highlighted Frosted-Glass "Shuffle Address" Button
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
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
                                glass.accentLavender.copy(alpha = if (glass.isDark) 0.32f else 0.18f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (uiState.isCreatingAccount) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = glass.accentPink,
                        )
                        Text(
                            text = "Shuffling Address...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = glass.accentPink,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Shuffle Address",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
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
                                text = "Poll every 15s for instant OTP codes",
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
