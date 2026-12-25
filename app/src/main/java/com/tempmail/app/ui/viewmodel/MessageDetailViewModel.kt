package com.tempmail.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tempmail.app.data.repository.TempMailRepository
import com.tempmail.app.model.MessageAttachment
import com.tempmail.app.model.MessageDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class MessageViewMode {
    HTML,
    TEXT,
}

data class MessageDetailUiState(
    val message: MessageDetail? = null,
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
    val downloadingAttachmentId: String? = null,
    val viewMode: MessageViewMode = MessageViewMode.HTML,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val deleted: Boolean = false,
)

class MessageDetailViewModel(
    private val messageId: String,
    private val repository: TempMailRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MessageDetailUiState())
    val uiState: StateFlow<MessageDetailUiState> = _uiState.asStateFlow()

    init {
        loadMessage()
    }

    fun loadMessage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val detail = repository.fetchMessageDetail(messageId)
                val initialMode = if (detail.hasHtml) MessageViewMode.HTML else MessageViewMode.TEXT
                _uiState.update {
                    it.copy(
                        message = detail,
                        isLoading = false,
                        viewMode = initialMode,
                        errorMessage = null,
                    )
                }
                if (!detail.seen) {
                    runCatching { repository.markMessageSeen(messageId, seen = true) }
                        .onSuccess {
                            _uiState.update { state ->
                                state.copy(message = state.message?.copy(seen = true))
                            }
                        }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Unable to load this message.",
                    )
                }
            }
        }
    }

    fun setViewMode(mode: MessageViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun toggleSeenStatus() {
        val current = _uiState.value.message ?: return
        val newSeen = !current.seen
        _uiState.update { it.copy(message = current.copy(seen = newSeen)) }
        viewModelScope.launch {
            try {
                repository.markMessageSeen(current.id, seen = newSeen)
                _uiState.update {
                    it.copy(
                        noticeMessage = if (newSeen) "Marked as read" else "Marked as unread",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        message = current,
                        errorMessage = e.message ?: "Failed to update read status.",
                    )
                }
            }
        }
    }

    fun deleteMessage() {
        val id = _uiState.value.message?.id ?: messageId
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            try {
                repository.deleteMessage(id)
                _uiState.update { it.copy(isDeleting = false, deleted = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        errorMessage = e.message ?: "Failed to delete message.",
                    )
                }
            }
        }
    }

    fun downloadAttachment(
        attachment: MessageAttachment,
        cacheDir: File,
        onReady: (File) -> Unit,
    ) {
        if (_uiState.value.downloadingAttachmentId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingAttachmentId = attachment.id) }
            try {
                val file = repository.downloadAttachment(attachment, cacheDir)
                _uiState.update { it.copy(downloadingAttachmentId = null) }
                onReady(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        downloadingAttachmentId = null,
                        noticeMessage = e.message ?: "Failed to download attachment.",
                    )
                }
            }
        }
    }

    fun clearNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    companion object {
        fun factory(
            messageId: String,
            repository: TempMailRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MessageDetailViewModel(messageId, repository) as T
            }
        }
    }
}
