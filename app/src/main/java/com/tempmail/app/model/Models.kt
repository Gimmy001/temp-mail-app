package com.tempmail.app.model

enum class MailProvider(val id: String, val displayName: String) {
    MAILDROP("maildrop", "Maildrop"),
    TEMP_MAIL_IO("temp_mail_io", "TempMail"),
    TEMPMAIL_PLUS("tempmail_plus", "MailPlus"),
    MAIL_TM("mail_tm", "mail.tm");

    companion object {
        fun fromId(id: String?): MailProvider {
            return entries.firstOrNull { it.id == id } ?: MAILDROP
        }
    }
}

data class TempAccount(
    val id: String,
    val address: String,
    val password: String,
    val token: String,
    val createdAt: String = "",
    val provider: MailProvider = MailProvider.MAIL_TM,
)

data class MailDomain(
    val id: String,
    val domain: String,
    val isActive: Boolean,
    val isPrivate: Boolean,
    val provider: MailProvider = MailProvider.MAIL_TM,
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

data class SavedHistoryMessage(
    val id: String,
    val fromName: String,
    val fromAddress: String,
    val subject: String,
    val preview: String,
    val otpCode: String? = null,
    val createdAt: String = "",
)

data class AddressHistoryEntry(
    val address: String,
    val provider: MailProvider,
    val accountId: String,
    val password: String,
    val token: String,
    val createdAt: String = "",
    val savedAtMillis: Long,
    val expiresAtMillis: Long,
    val tag: String = "",
    val messages: List<SavedHistoryMessage> = emptyList(),
)

