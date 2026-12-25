package com.tempmail.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HydraCollection<T>(
    @SerialName("hydra:member")
    val members: List<T> = emptyList(),
    @SerialName("hydra:totalItems")
    val totalItems: Int = 0,
)

@Serializable
data class DomainDto(
    val id: String = "",
    val domain: String = "",
    val isActive: Boolean = false,
    val isPrivate: Boolean = false,
)

@Serializable
data class AccountCredentialsRequest(
    val address: String,
    val password: String,
)

@Serializable
data class AccountDto(
    val id: String = "",
    val address: String = "",
    val quota: Long = 0,
    val used: Long = 0,
    val isDisabled: Boolean = false,
    val isDeleted: Boolean = false,
    val createdAt: String = "",
)

@Serializable
data class TokenResponse(
    val id: String = "",
    val token: String = "",
)

@Serializable
data class ParticipantDto(
    val name: String = "",
    val address: String = "",
)

@Serializable
data class MessageSummaryDto(
    val id: String = "",
    val from: ParticipantDto = ParticipantDto(),
    val to: List<ParticipantDto> = emptyList(),
    val subject: String = "",
    val intro: String = "",
    val seen: Boolean = false,
    val isDeleted: Boolean = false,
    val hasAttachments: Boolean = false,
    val size: Long = 0,
    val createdAt: String = "",
)

@Serializable
data class AttachmentDto(
    val id: String = "",
    val filename: String = "",
    val contentType: String = "application/octet-stream",
    val size: Long = 0,
    val downloadUrl: String = "",
)

@Serializable
data class MessageDetailDto(
    val id: String = "",
    val from: ParticipantDto = ParticipantDto(),
    val to: List<ParticipantDto> = emptyList(),
    val cc: List<String> = emptyList(),
    val subject: String = "",
    val seen: Boolean = false,
    val text: String? = null,
    val html: List<String> = emptyList(),
    val hasAttachments: Boolean = false,
    val attachments: List<AttachmentDto> = emptyList(),
    val size: Long = 0,
    val createdAt: String = "",
)
