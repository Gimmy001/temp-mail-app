package com.tempmail.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tempmail.app.data.repository.TempMailRepository
import com.tempmail.app.model.AddressHistoryEntry
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.model.SavedHistoryMessage
import com.tempmail.app.model.TempAccount
import com.tempmail.app.ui.components.GhostMood
import com.tempmail.app.util.OtpExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class InboxUiState(
    val account: TempAccount? = null,
    val messages: List<MessageSummary> = emptyList(),
    val domains: List<MailDomain> = emptyList(),
    val isInitializing: Boolean = true,
    val isRefreshing: Boolean = false,
    val isCreatingAccount: Boolean = false,
    val isLoadingDomains: Boolean = false,
    val autoRefreshEnabled: Boolean = true,
    val lastUpdatedMillis: Long? = null,
    val errorMessage: String? = null,
    val dialogErrorMessage: String? = null,
    val showCreateDialog: Boolean = false,
    val statusNotice: String? = null,
    val ghostMood: GhostMood = GhostMood.IDLE,
    val ghostMoodTrigger: Int = 0,
    val sessionExpiryMillis: Long = 0L,
    val sessionDurationMinutes: Int = 10,
    val remainingSessionSeconds: Long = 600L,
    val isTimerPaused: Boolean = false,
    val isPremiumPreview: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val activeTag: String = "",
    val addressHistory: List<AddressHistoryEntry> = emptyList(),
    val newEmailToast: MessageSummary? = null,
    val pendingNotificationMessage: MessageSummary? = null,
    val errorShakeTrigger: Int = 0,
) {
    val unreadCount: Int
        get() = messages.count { !it.seen }

    val latestOtp: String?
        get() = messages.firstNotNullOfOrNull { OtpExtractor.extractOtp(it.subject, it.intro) }

    val isSessionExpired: Boolean
        get() = sessionExpiryMillis > 0L && remainingSessionSeconds <= 0L
}

class InboxViewModel(
    private val repository: TempMailRepository,
) : ViewModel() {

    private val initialDuration = repository.getSessionDurationMinutes()
    private val initialExpiry = repository.getSessionExpiryMillis()
    private val initialRemaining = if (initialExpiry > 0L) {
        ((initialExpiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
    } else {
        initialDuration * 60L
    }

    private val _uiState = MutableStateFlow(
        InboxUiState(
            account = repository.getCachedAccount(),
            sessionExpiryMillis = initialExpiry,
            sessionDurationMinutes = initialDuration,
            remainingSessionSeconds = initialRemaining,
            isPremiumPreview = repository.isPremiumPreview(),
            hapticsEnabled = repository.isHapticsEnabled(),
            notificationsEnabled = repository.isNotificationsEnabled(),
            activeTag = repository.getActiveTag(),
            addressHistory = repository.loadAddressHistory(),
        ),
    )
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null
    private var countdownJob: Job? = null
    private var moodResetJob: Job? = null
    private var toastDismissJob: Job? = null
    private var knownMessageIds: Set<String> = emptySet()
    private var hasCompletedInitialFetch = false
    private var sessionEpoch: Long = 0L

    init {
        startCountdownTicker()
        initializeInbox()
    }

    private fun startCountdownTicker() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val state = _uiState.value

                // Auto-prune history entries whose 30-minute window expired
                val activeHistory = state.addressHistory.filter { it.expiresAtMillis > now }
                if (activeHistory.size != state.addressHistory.size) {
                    repository.saveAddressHistory(activeHistory)
                    _uiState.update { it.copy(addressHistory = activeHistory) }
                }

                val expiry = state.sessionExpiryMillis
                if (state.isTimerPaused) {
                    // Push expiry forward while paused so remaining time stays locked
                    if (state.remainingSessionSeconds > 0L) {
                        val lockedExpiry = now + state.remainingSessionSeconds * 1000L
                        repository.setSessionExpiryMillis(lockedExpiry)
                        _uiState.update { it.copy(sessionExpiryMillis = lockedExpiry) }
                    }
                } else if (expiry > 0L) {
                    val remaining = ((expiry - now) / 1000L).coerceAtLeast(0L)
                    if (remaining == 0L && !state.isCreatingAccount && !state.isInitializing) {
                        // Archive current session before auto-rotating at 00:00
                        generateRandomAddress(noticeMessage = "Timer reset · Previous email saved in History")
                    } else if (remaining != state.remainingSessionSeconds) {
                        _uiState.update { it.copy(remainingSessionSeconds = remaining) }
                    }
                }
                delay(1_000L)
            }
        }
    }

    private fun triggerGhostMood(mood: GhostMood, autoResetMillis: Long = 1_600L) {
        moodResetJob?.cancel()
        _uiState.update {
            it.copy(
                ghostMood = mood,
                ghostMoodTrigger = it.ghostMoodTrigger + 1,
            )
        }
        if (mood == GhostMood.HAPPY || mood == GhostMood.SAD) {
            moodResetJob = viewModelScope.launch {
                delay(autoResetMillis)
                _uiState.update { state ->
                    if (state.isRefreshing) state.copy(ghostMood = GhostMood.SCANNING)
                    else state.copy(ghostMood = GhostMood.IDLE)
                }
            }
        }
    }

    private fun showNewEmailToast(message: MessageSummary) {
        toastDismissJob?.cancel()
        _uiState.update { it.copy(newEmailToast = message) }
        toastDismissJob = viewModelScope.launch {
            delay(4_500L)
            _uiState.update { it.copy(newEmailToast = null) }
        }
    }

    fun dismissNewEmailToast() {
        toastDismissJob?.cancel()
        _uiState.update { it.copy(newEmailToast = null) }
    }

    fun notifyEmailCopied() {
        triggerGhostMood(GhostMood.HAPPY)
        _uiState.update { it.copy(statusNotice = "Email address copied") }
    }

    fun notifyOtpCopied(otp: String) {
        triggerGhostMood(GhostMood.HAPPY)
        _uiState.update { it.copy(statusNotice = "OTP $otp copied") }
    }

    fun notifyInvalidInput() {
        triggerGhostMood(GhostMood.SAD)
        _uiState.update { it.copy(errorShakeTrigger = it.errorShakeTrigger + 1) }
    }

    fun initializeInbox() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInitializing = true,
                    errorMessage = null,
                    ghostMood = GhostMood.SCANNING,
                )
            }
            try {
                val account = repository.getOrCreateAccount()
                val expiry = repository.ensureActiveSessionExpiry()
                val duration = repository.getSessionDurationMinutes()
                val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                _uiState.update {
                    it.copy(
                        account = account,
                        sessionExpiryMillis = expiry,
                        sessionDurationMinutes = duration,
                        remainingSessionSeconds = remaining,
                    )
                }
                val messages = repository.fetchMessages()
                knownMessageIds = messages.map { it.id }.toSet()
                hasCompletedInitialFetch = true
                _uiState.update {
                    it.copy(
                        messages = messages,
                        isInitializing = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        errorMessage = null,
                        ghostMood = GhostMood.IDLE,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                triggerGhostMood(GhostMood.SAD)
                _uiState.update {
                    it.copy(
                        isInitializing = false,
                        errorMessage = e.message ?: "Unable to connect. Check your internet connection.",
                        errorShakeTrigger = it.errorShakeTrigger + 1,
                    )
                }
            }
        }
    }

    fun refreshInbox(silent: Boolean = false) {
        if (_uiState.value.isRefreshing || _uiState.value.isCreatingAccount) return
        viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        isRefreshing = true,
                        errorMessage = null,
                        ghostMood = GhostMood.SCANNING,
                    )
                }
            } else {
                _uiState.update { it.copy(ghostMood = GhostMood.SCANNING) }
            }
            val requestEpoch = sessionEpoch
            try {
                val initialAccount = repository.getOrCreateAccount()
                val messages = repository.fetchMessages()
                if (requestEpoch != sessionEpoch) {
                    _uiState.update { it.copy(isRefreshing = false) }
                    return@launch
                }
                val account = repository.getCachedAccount() ?: initialAccount
                val newestUnseen = if (hasCompletedInitialFetch) {
                    messages.firstOrNull { it.id !in knownMessageIds }
                } else {
                    null
                }
                knownMessageIds = messages.map { it.id }.toSet()
                hasCompletedInitialFetch = true

                _uiState.update {
                    it.copy(
                        account = account,
                        messages = messages,
                        isInitializing = false,
                        isRefreshing = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        errorMessage = null,
                        ghostMood = if (newestUnseen != null) GhostMood.HAPPY else GhostMood.IDLE,
                    )
                }
                if (newestUnseen != null) {
                    triggerGhostMood(GhostMood.HAPPY)
                    showNewEmailToast(newestUnseen)
                    if (_uiState.value.notificationsEnabled) {
                        _uiState.update { it.copy(pendingNotificationMessage = newestUnseen) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (requestEpoch != sessionEpoch) {
                    _uiState.update { it.copy(isRefreshing = false) }
                    return@launch
                }
                triggerGhostMood(GhostMood.SAD)
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        errorShakeTrigger = if (silent) it.errorShakeTrigger else it.errorShakeTrigger + 1,
                        errorMessage = if (silent) {
                            it.errorMessage
                        } else {
                            "Connection hiccup—retrying automatically..."
                        },
                    )
                }
            }
        }
    }

    fun startAutoRefresh() {
        if (autoRefreshJob?.isActive == true) return
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(AUTO_REFRESH_INTERVAL_MS)
                val state = _uiState.value
                if (state.autoRefreshEnabled && !state.isInitializing && !state.isCreatingAccount && !state.isRefreshing) {
                    refreshInbox(silent = true)
                }
            }
        }
    }

    fun stopAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    fun toggleAutoRefresh() {
        _uiState.update { it.copy(autoRefreshEnabled = !it.autoRefreshEnabled) }
    }

    fun consumePendingNotification() {
        _uiState.update { it.copy(pendingNotificationMessage = null) }
    }

    fun toggleNotifications() {
        val next = !_uiState.value.notificationsEnabled
        repository.setNotificationsEnabled(next)
        _uiState.update {
            it.copy(
                notificationsEnabled = next,
                statusNotice = if (next) "Background mail alerts enabled" else "Background mail alerts paused",
            )
        }
    }

    fun toggleTimerPause() {
        val nextPaused = !_uiState.value.isTimerPaused
        _uiState.update {
            it.copy(
                isTimerPaused = nextPaused,
                statusNotice = if (nextPaused) "OTP Lock timer paused" else "OTP Lock timer resumed",
            )
        }
    }

    fun extendSessionBy(extraMinutes: Int = 10) {
        val expiry = repository.extendSessionBy(extraMinutes)
        val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        triggerGhostMood(GhostMood.HAPPY)
        _uiState.update {
            it.copy(
                sessionExpiryMillis = expiry,
                remainingSessionSeconds = remaining,
                isTimerPaused = false,
                statusNotice = "Extended by +$extraMinutes min",
            )
        }
    }

    fun updateActiveTag(tag: String) {
        val cleaned = tag.trim().take(24)
        repository.setActiveTag(cleaned)
        _uiState.update { it.copy(activeTag = cleaned) }
    }

    private fun archiveCurrentSessionToHistory() {
        val state = _uiState.value
        val currentAccount = state.account ?: return
        val now = System.currentTimeMillis()
        val savedMessages = state.messages.map { msg ->
            SavedHistoryMessage(
                id = msg.id,
                fromName = msg.from.displayName,
                fromAddress = msg.from.address,
                subject = msg.subject,
                preview = msg.intro,
                otpCode = OtpExtractor.extractOtp(msg.subject, msg.intro),
                createdAt = msg.createdAt,
            )
        }
        val entry = AddressHistoryEntry(
            address = currentAccount.address,
            provider = currentAccount.provider,
            accountId = currentAccount.id,
            password = currentAccount.password,
            token = currentAccount.token,
            createdAt = currentAccount.createdAt,
            savedAtMillis = now,
            expiresAtMillis = now + TempMailRepository.HISTORY_TTL_MILLIS,
            tag = state.activeTag,
            messages = savedMessages,
        )
        val updated = (listOf(entry) + state.addressHistory.filterNot {
            it.address.equals(entry.address, ignoreCase = true)
        })
            .filter { it.expiresAtMillis > now }
            .take(TempMailRepository.MAX_HISTORY_ENTRIES)
        repository.saveAddressHistory(updated)
        _uiState.update { it.copy(addressHistory = updated, activeTag = "") }
        repository.setActiveTag("")
    }

    fun updateHistoryTag(address: String, tag: String) {
        val cleaned = tag.trim().take(24)
        val updated = _uiState.value.addressHistory.map { entry ->
            if (entry.address.equals(address, ignoreCase = true)) entry.copy(tag = cleaned) else entry
        }
        repository.saveAddressHistory(updated)
        _uiState.update { it.copy(addressHistory = updated) }
    }

    fun deleteHistoryEntry(address: String) {
        val updated = _uiState.value.addressHistory.filterNot {
            it.address.equals(address, ignoreCase = true)
        }
        repository.saveAddressHistory(updated)
        _uiState.update { it.copy(addressHistory = updated, statusNotice = "Removed from History") }
    }

    fun clearAllHistory() {
        repository.saveAddressHistory(emptyList())
        _uiState.update { it.copy(addressHistory = emptyList(), statusNotice = "History cleared") }
    }

    fun restoreFromHistory(entry: AddressHistoryEntry) {
        archiveCurrentSessionToHistory()
        sessionEpoch += 1
        knownMessageIds = emptySet()
        hasCompletedInitialFetch = false
        val restored = repository.restoreAccountFromHistory(entry)
        val remainingHistory = _uiState.value.addressHistory.filterNot {
            it.address.equals(entry.address, ignoreCase = true)
        }
        repository.saveAddressHistory(remainingHistory)
        val duration = repository.getSessionDurationMinutes()
        val expiry = repository.startOrExtendSession(duration)
        val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        triggerGhostMood(GhostMood.HAPPY)
        _uiState.update {
            it.copy(
                account = restored,
                activeTag = entry.tag,
                addressHistory = remainingHistory,
                messages = emptyList(),
                isTimerPaused = false,
                sessionExpiryMillis = expiry,
                remainingSessionSeconds = remaining,
                statusNotice = "Restored ${entry.address}",
            )
        }
        refreshInbox(silent = false)
    }

    fun switchDomainKeepUsername() {
        val currentAddress = _uiState.value.account?.address ?: run {
            generateRandomAddress()
            return
        }
        archiveCurrentSessionToHistory()
        sessionEpoch += 1
        knownMessageIds = emptySet()
        hasCompletedInitialFetch = false
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingAccount = true,
                    messages = emptyList(),
                    newEmailToast = null,
                    errorMessage = null,
                    isTimerPaused = false,
                    ghostMood = GhostMood.SCANNING,
                )
            }
            try {
                val account = repository.switchDomainKeepUsername(currentAddress)
                val duration = repository.getSessionDurationMinutes()
                val expiry = repository.startOrExtendSession(duration)
                val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                knownMessageIds = emptySet()
                hasCompletedInitialFetch = true
                triggerGhostMood(GhostMood.HAPPY)
                _uiState.update {
                    it.copy(
                        account = account,
                        messages = emptyList(),
                        newEmailToast = null,
                        isInitializing = false,
                        isCreatingAccount = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        sessionExpiryMillis = expiry,
                        sessionDurationMinutes = duration,
                        remainingSessionSeconds = remaining,
                        statusNotice = "Switched domain · Saved previous in History",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                triggerGhostMood(GhostMood.SAD)
                _uiState.update {
                    it.copy(
                        isCreatingAccount = false,
                        errorShakeTrigger = it.errorShakeTrigger + 1,
                        errorMessage = e.message ?: "Could not switch domain right now.",
                    )
                }
            }
        }
    }

    fun extendSession(minutes: Int) {
        val expiry = repository.startOrExtendSession(minutes)
        val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        triggerGhostMood(GhostMood.HAPPY)
        _uiState.update {
            it.copy(
                sessionExpiryMillis = expiry,
                sessionDurationMinutes = if (minutes >= 30) 30 else 10,
                remainingSessionSeconds = remaining,
                isTimerPaused = false,
                statusNotice = "Session locked for ${if (minutes >= 30) 30 else 10} minutes",
            )
        }
    }

    fun setPremiumPreview(enabled: Boolean) {
        repository.setPremiumPreview(enabled)
        val duration = if (enabled) 30 else 10
        val expiry = repository.startOrExtendSession(duration)
        val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        triggerGhostMood(if (enabled) GhostMood.HAPPY else GhostMood.IDLE)
        _uiState.update {
            it.copy(
                isPremiumPreview = enabled,
                sessionDurationMinutes = duration,
                sessionExpiryMillis = expiry,
                remainingSessionSeconds = remaining,
                isTimerPaused = false,
                statusNotice = if (enabled) "Pro preview enabled · 30m OTP Lock active" else "Switched to Free · 10m OTP Lock",
            )
        }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.hapticsEnabled
        repository.setHapticsEnabled(next)
        _uiState.update {
            it.copy(
                hapticsEnabled = next,
                statusNotice = if (next) "Haptic feedback enabled" else "Haptic feedback muted",
            )
        }
    }

    fun burnAndResetSession() {
        repository.clearSession()
        _uiState.update { it.copy(account = null, activeTag = "", isTimerPaused = false) }
        generateRandomAddress(noticeMessage = "Session burned · Fresh Ghost address ready")
    }

    fun generateRandomAddress(noticeMessage: String = "New address ready · Previous saved in History") {
        val currentDomain = _uiState.value.account?.address?.substringAfter("@", "")
        archiveCurrentSessionToHistory()
        sessionEpoch += 1
        knownMessageIds = emptySet()
        hasCompletedInitialFetch = false
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingAccount = true,
                    messages = emptyList(),
                    newEmailToast = null,
                    errorMessage = null,
                    dialogErrorMessage = null,
                    isTimerPaused = false,
                    ghostMood = GhostMood.SCANNING,
                )
            }
            try {
                val account = repository.shuffleRandomAccount(currentDomain = currentDomain)
                val duration = repository.getSessionDurationMinutes()
                val expiry = repository.startOrExtendSession(duration)
                val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                knownMessageIds = emptySet()
                hasCompletedInitialFetch = true
                triggerGhostMood(GhostMood.HAPPY)
                _uiState.update {
                    it.copy(
                        account = account,
                        messages = emptyList(),
                        newEmailToast = null,
                        isInitializing = false,
                        isCreatingAccount = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        sessionExpiryMillis = expiry,
                        sessionDurationMinutes = duration,
                        remainingSessionSeconds = remaining,
                        showCreateDialog = false,
                        statusNotice = noticeMessage,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message ?: "Could not create a new email address."
                triggerGhostMood(GhostMood.SAD)
                _uiState.update {
                    it.copy(
                        isCreatingAccount = false,
                        errorShakeTrigger = it.errorShakeTrigger + 1,
                        errorMessage = if (it.showCreateDialog) it.errorMessage else message,
                        dialogErrorMessage = if (it.showCreateDialog) message else null,
                    )
                }
            }
        }
    }

    fun createCustomAddress(localPart: String, domain: String?) {
        createAddress(customLocalPart = localPart, selectedDomain = domain, closeDialogOnSuccess = true)
    }

    private fun createAddress(
        customLocalPart: String?,
        selectedDomain: String?,
        closeDialogOnSuccess: Boolean,
    ) {
        archiveCurrentSessionToHistory()
        sessionEpoch += 1
        knownMessageIds = emptySet()
        hasCompletedInitialFetch = false
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingAccount = true,
                    messages = emptyList(),
                    newEmailToast = null,
                    errorMessage = null,
                    dialogErrorMessage = null,
                    ghostMood = GhostMood.SCANNING,
                )
            }
            try {
                val account = repository.createNewAccount(
                    customLocalPart = customLocalPart,
                    selectedDomain = selectedDomain,
                )
                val duration = repository.getSessionDurationMinutes()
                val expiry = repository.startOrExtendSession(duration)
                val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                knownMessageIds = emptySet()
                hasCompletedInitialFetch = true
                triggerGhostMood(GhostMood.HAPPY)
                _uiState.update {
                    it.copy(
                        account = account,
                        messages = emptyList(),
                        newEmailToast = null,
                        isInitializing = false,
                        isCreatingAccount = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        sessionExpiryMillis = expiry,
                        sessionDurationMinutes = duration,
                        remainingSessionSeconds = remaining,
                        showCreateDialog = if (closeDialogOnSuccess) false else it.showCreateDialog,
                        statusNotice = "New Ghost Mail address ready",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message ?: "Could not create a new email address."
                triggerGhostMood(GhostMood.SAD)
                _uiState.update {
                    it.copy(
                        isCreatingAccount = false,
                        errorShakeTrigger = it.errorShakeTrigger + 1,
                        errorMessage = if (it.showCreateDialog) it.errorMessage else message,
                        dialogErrorMessage = if (it.showCreateDialog) message else null,
                    )
                }
            }
        }
    }

    fun openCreateDialog() {
        _uiState.update { it.copy(showCreateDialog = true, dialogErrorMessage = null) }
        if (_uiState.value.domains.isEmpty()) {
            loadDomains()
        }
    }

    fun dismissCreateDialog() {
        _uiState.update { it.copy(showCreateDialog = false, dialogErrorMessage = null) }
    }

    fun loadDomains() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDomains = true, dialogErrorMessage = null) }
            try {
                val domains = repository.fetchActiveDomains()
                _uiState.update { it.copy(domains = domains, isLoadingDomains = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                triggerGhostMood(GhostMood.SAD)
                _uiState.update {
                    it.copy(
                        isLoadingDomains = false,
                        dialogErrorMessage = e.message ?: "Unable to fetch available domains.",
                        errorShakeTrigger = it.errorShakeTrigger + 1,
                    )
                }
            }
        }
    }

    fun deleteMessage(messageId: String) {
        _uiState.update {
            it.copy(messages = it.messages.filterNot { msg -> msg.id == messageId })
        }
        knownMessageIds = knownMessageIds - messageId
        triggerGhostMood(GhostMood.SAD)
        viewModelScope.launch {
            try {
                repository.deleteMessage(messageId)
                _uiState.update { it.copy(statusNotice = "Message deleted") }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(statusNotice = "Message deleted") }
            }
        }
    }

    fun toggleMessageSeen(messageId: String) {
        val current = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val newSeen = !current.seen
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(seen = newSeen) else msg
                },
            )
        }
        viewModelScope.launch {
            runCatching { repository.markMessageSeen(messageId, seen = newSeen) }
        }
    }

    fun markMessageLocallySeen(messageId: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(seen = true) else msg
                },
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    companion object {
        const val AUTO_REFRESH_INTERVAL_MS = 5_000L

        fun factory(repository: TempMailRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return InboxViewModel(repository) as T
                }
            }
    }
}
