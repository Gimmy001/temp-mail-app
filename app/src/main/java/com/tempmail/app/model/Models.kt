package com.tempmail.app.model

data class TempAccount(
    val id: String,
    val address: String,
    val password: String,
    val token: String,
    val createdAt: String = "",
)

data class MailDomain(
    val id: String,
    val domain: String,
    val isActive: Boolean,
    val isPrivate: Boolean,
)

data class EmailParticipant(
    val name: String,
    val address: String,
) {
    val displayName: String
        get() = name.trim().ifEmpty { address.substringBefore("@").ifEmpty { address } }
}

data class MessageSummary(
    val id: String,
    val from: EmailParticipant,
    val to: List<EmailParticipant>,
    val subject: String,
    val intro: String,
    val seen: Boolean,
    val hasAttachments: Boolean,
    val sizeBytes: Long,
    val createdAt: String,
)

data class MessageAttachment(
    val id: String,
    val filename: String,
    val contentType: String,
    val sizeBytes: Long,
    val downloadUrl: String,
)

data class MessageDetail(
    val id: String,
    val from: EmailParticipant,
    val to: List<EmailParticipant>,
    val cc: List<String>,
    val subject: String,
    val textBody: String,
    val htmlBody: String,
    val seen: Boolean,
    val hasAttachments: Boolean,
    val attachments: List<MessageAttachment>,
    val sizeBytes: Long,
    val createdAt: String,
) {
    val hasHtml: Boolean
        get() = htmlBody.isNotBlank()
}
