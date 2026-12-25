package com.tempmail.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tempmail.app.data.repository.TempMailRepository
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.model.TempAccount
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
) {
    val unreadCount: Int
        get() = messages.count { !it.seen }
}

class InboxViewModel(
    private val repository: TempMailRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        InboxUiState(
            account = repository.getCachedAccount(),
        ),
    )
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null

    init {
        initializeInbox()
    }

    fun initializeInbox() {
        viewModelScope.launch {
            _uiState.update { it.copy(isInitializing = true, errorMessage = null) }
            try {
                val account = repository.getOrCreateAccount()
                _uiState.update { it.copy(account = account) }
                val messages = repository.fetchMessages()
                _uiState.update {
                    it.copy(
                        messages = messages,
                        isInitializing = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isInitializing = false,
                        errorMessage = e.message ?: "Unable to connect to mail.tm. Check your internet connection.",
                    )
                }
            }
        }
    }

    fun refreshInbox(silent: Boolean = false) {
        if (_uiState.value.isRefreshing || _uiState.value.isCreatingAccount) return
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            }
            try {
                val account = repository.getOrCreateAccount()
                val messages = repository.fetchMessages()
                _uiState.update {
                    it.copy(
                        account = account,
                        messages = messages,
                        isInitializing = false,
                        isRefreshing = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = if (silent && it.messages.isNotEmpty()) {
                            it.errorMessage
                        } else {
                            e.message ?: "Failed to refresh inbox."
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

    fun generateRandomAddress() {
        createAddress(customLocalPart = null, selectedDomain = null, closeDialogOnSuccess = true)
    }

    fun createCustomAddress(localPart: String, domain: String?) {
        createAddress(customLocalPart = localPart, selectedDomain = domain, closeDialogOnSuccess = true)
    }

    private fun createAddress(
        customLocalPart: String?,
        selectedDomain: String?,
        closeDialogOnSuccess: Boolean,
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingAccount = true,
                    errorMessage = null,
                    dialogErrorMessage = null,
                )
            }
            try {
                val account = repository.createNewAccount(
                    customLocalPart = customLocalPart,
                    selectedDomain = selectedDomain,
                )
                _uiState.update {
                    it.copy(
                        account = account,
                        messages = emptyList(),
                        isInitializing = false,
                        isCreatingAccount = false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                        showCreateDialog = if (closeDialogOnSuccess) false else it.showCreateDialog,
                        statusNotice = "New email address ready",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message ?: "Could not create a new email address."
                _uiState.update {
                    it.copy(
                        isCreatingAccount = false,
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
                _uiState.update {
                    it.copy(
                        isLoadingDomains = false,
                        dialogErrorMessage = e.message ?: "Unable to fetch available domains.",
                    )
                }
            }
        }
    }

    fun deleteMessage(messageId: String) {
        val previousMessages = _uiState.value.messages
        _uiState.update {
            it.copy(messages = it.messages.filterNot { msg -> msg.id == messageId })
        }
        viewModelScope.launch {
            try {
                repository.deleteMessage(messageId)
                _uiState.update { it.copy(statusNotice = "Message deleted") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        messages = previousMessages,
                        errorMessage = e.message ?: "Failed to delete message.",
                    )
                }
            }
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
        const val AUTO_REFRESH_INTERVAL_MS = 15_000L

        fun factory(repository: TempMailRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return InboxViewModel(repository) as T
                }
            }
    }
}
