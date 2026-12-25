package com.tempmail.app.data.repository

import com.tempmail.app.data.api.AccountCredentialsRequest
import com.tempmail.app.data.api.AttachmentDto
import com.tempmail.app.data.api.DomainDto
import com.tempmail.app.data.api.MailTmApi
import com.tempmail.app.data.api.MessageDetailDto
import com.tempmail.app.data.api.MessageSummaryDto
import com.tempmail.app.data.api.ParticipantDto
import com.tempmail.app.data.local.AccountStorage
import com.tempmail.app.model.EmailParticipant
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MessageAttachment
import com.tempmail.app.model.MessageDetail
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.model.TempAccount
import com.tempmail.app.util.EmailContentHelper
import com.tempmail.app.util.RandomCredentialsGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException

class TempMailRepository(
    private val api: MailTmApi,
    private val storage: AccountStorage,
    private val okHttpClient: OkHttpClient,
) {

    fun getCachedAccount(): TempAccount? = storage.getAccount()

    fun isDarkModeOverride(): Boolean? = storage.isDarkModeOverride()

    fun setDarkModeOverride(enabled: Boolean?) {
        storage.setDarkModeOverride(enabled)
    }

    suspend fun getOrCreateAccount(): TempAccount {
        return storage.getAccount() ?: createNewAccount()
    }

    suspend fun fetchActiveDomains(): List<MailDomain> {
        val response = api.getDomains(page = 1)
        val domains = response.members
            .map { it.toDomain() }
            .filter { it.isActive && !it.isPrivate && it.domain.isNotBlank() }
        if (domains.isEmpty()) {
            throw IOException("No active mail.tm domains are currently available.")
        }
        return domains
    }

    suspend fun createNewAccount(
        customLocalPart: String? = null,
        selectedDomain: String? = null,
    ): TempAccount {
        val domainName = if (!selectedDomain.isNullOrBlank()) {
            selectedDomain.trim()
        } else {
            fetchActiveDomains().first().domain
        }

        val localPart = if (!customLocalPart.isNullOrBlank()) {
            val sanitized = RandomCredentialsGenerator.sanitizeLocalPart(customLocalPart)
            if (sanitized.length < 3) {
                throw IllegalArgumentException("Username must be at least 3 valid characters (letters, numbers, ., _, -).")
            }
            sanitized
        } else {
            RandomCredentialsGenerator.generateLocalPart()
        }

        val address = "$localPart@$domainName"
        val password = RandomCredentialsGenerator.generatePassword()
        val credentials = AccountCredentialsRequest(address = address, password = password)

        val accountDto = try {
            api.createAccount(credentials)
        } catch (e: HttpException) {
            throw IOException(parseHttpError(e, "Failed to create disposable email address."))
        }

        val tokenResponse = try {
            api.createToken(credentials)
        } catch (e: HttpException) {
            throw IOException(parseHttpError(e, "Account created, but failed to obtain access token."))
        }

        val newAccount = TempAccount(
            id = accountDto.id,
            address = accountDto.address.ifBlank { address },
            password = password,
            token = tokenResponse.token,
            createdAt = accountDto.createdAt,
        )
        storage.saveAccount(newAccount)
        return newAccount
    }

    suspend fun fetchMessages(): List<MessageSummary> {
        val account = getOrCreateAccount()
        return executeWithTokenRefresh(account) { token ->
            api.getMessages(authorization = bearer(token), page = 1)
                .members
                .filterNot { it.isDeleted }
                .map { it.toDomain() }
        }
    }

    suspend fun fetchMessageDetail(messageId: String): MessageDetail {
        val account = getOrCreateAccount()
        return executeWithTokenRefresh(account) { token ->
            api.getMessageDetail(authorization = bearer(token), messageId = messageId).toDomain()
        }
    }

    suspend fun markMessageSeen(messageId: String, seen: Boolean = true) {
        val account = getOrCreateAccount()
        val body = """{"seen":$seen}""".toRequestBody(MERGE_PATCH_MEDIA_TYPE)
        executeWithTokenRefresh(account) { token ->
            val response = api.updateMessageSeen(
                authorization = bearer(token),
                messageId = messageId,
                body = body,
            )
            if (response.code() == 401) {
                throw HttpException(response)
            }
            if (!response.isSuccessful) {
                throw IOException("Could not update message read status (HTTP ${response.code()}).")
            }
        }
    }

    suspend fun deleteMessage(messageId: String) {
        val account = getOrCreateAccount()
        executeWithTokenRefresh(account) { token ->
            val response = api.deleteMessage(
                authorization = bearer(token),
                messageId = messageId,
            )
            if (response.code() == 401) {
                throw HttpException(response)
            }
            if (!response.isSuccessful && response.code() != 404) {
                throw IOException("Could not delete message (HTTP ${response.code()}).")
            }
        }
    }

    suspend fun downloadAttachment(attachment: MessageAttachment, destinationDir: File): File {
        val account = getOrCreateAccount()
        val resolvedUrl = resolveAttachmentUrl(attachment.downloadUrl)
        return withContext(Dispatchers.IO) {
            destinationDir.mkdirs()
            val safeName = attachment.filename
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "attachment_${attachment.id}" }
            val targetFile = File(destinationDir, safeName)

            val response = executeAttachmentRequest(resolvedUrl, account.token).let { first ->
                if (first.code == 401) {
                    first.close()
                    val refreshed = refreshToken(account)
                    executeAttachmentRequest(resolvedUrl, refreshed.token)
                } else {
                    first
                }
            }

            response.use { res ->
                if (!res.isSuccessful) {
                    throw IOException("Failed to download attachment (HTTP ${res.code}).")
                }
                val body = res.body ?: throw IOException("Empty attachment response.")
                targetFile.outputStream().use { output ->
                    body.byteStream().copyTo(output)
                }
            }
            targetFile
        }
    }

    private fun executeAttachmentRequest(url: String, token: String) = okHttpClient.newCall(
        Request.Builder()
            .url(url)
            .header("Authorization", bearer(token))
            .build(),
    ).execute()

    private fun resolveAttachmentUrl(downloadUrl: String): String {
        val trimmed = downloadUrl.trim()
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("/") -> MailTmApi.BASE_URL.trimEnd('/') + trimmed
            else -> MailTmApi.BASE_URL + trimmed
        }
    }

    private suspend fun <T> executeWithTokenRefresh(
        account: TempAccount,
        block: suspend (token: String) -> T,
    ): T {
        return try {
            block(account.token)
        } catch (e: HttpException) {
            if (e.code() == 401) {
                val refreshed = refreshToken(account)
                block(refreshed.token)
            } else {
                throw IOException(parseHttpError(e, "Request failed (HTTP ${e.code()})."))
            }
        }
    }

    private suspend fun refreshToken(account: TempAccount): TempAccount {
        val tokenResponse = try {
            api.createToken(
                AccountCredentialsRequest(
                    address = account.address,
                    password = account.password,
                ),
            )
        } catch (e: HttpException) {
            if (e.code() == 401 || e.code() == 404) {
                storage.clearAccount()
                return createNewAccount()
            }
            throw IOException(parseHttpError(e, "Session expired and could not be refreshed."))
        }
        val updated = account.copy(token = tokenResponse.token)
        storage.saveAccount(updated)
        return updated
    }

    private fun parseHttpError(exception: HttpException, fallback: String): String {
        return when (exception.code()) {
            422 -> "This address is already taken or invalid. Try a different username."
            429 -> "Too many requests to mail.tm. Please wait a moment and try again."
            404 -> "The requested item was not found on mail.tm."
            else -> fallback
        }
    }

    private fun bearer(token: String) = "Bearer $token"

    private fun DomainDto.toDomain() = MailDomain(
        id = id,
        domain = domain,
        isActive = isActive,
        isPrivate = isPrivate,
    )

    private fun ParticipantDto.toDomain() = EmailParticipant(
        name = name,
        address = address,
    )

    private fun MessageSummaryDto.toDomain() = MessageSummary(
        id = id,
        from = from.toDomain(),
        to = to.map { it.toDomain() },
        subject = subject.ifBlank { "(No subject)" },
        intro = intro,
        seen = seen,
        hasAttachments = hasAttachments,
        sizeBytes = size,
        createdAt = createdAt,
    )

    private fun AttachmentDto.toDomain() = MessageAttachment(
        id = id,
        filename = filename.ifBlank { "attachment" },
        contentType = contentType,
        sizeBytes = size,
        downloadUrl = downloadUrl,
    )

    private fun MessageDetailDto.toDomain(): MessageDetail {
        val combinedHtml = html.joinToString(separator = "\n").trim()
        val resolvedText = text?.trim().takeUnless { it.isNullOrBlank() }
            ?: EmailContentHelper.htmlToPlainText(combinedHtml)
        return MessageDetail(
            id = id,
            from = from.toDomain(),
            to = to.map { it.toDomain() },
            cc = cc,
            subject = subject.ifBlank { "(No subject)" },
            textBody = resolvedText,
            htmlBody = combinedHtml,
            seen = seen,
            hasAttachments = hasAttachments || attachments.isNotEmpty(),
            attachments = attachments.map { it.toDomain() },
            sizeBytes = size,
            createdAt = createdAt,
        )
    }

    private companion object {
        val MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json".toMediaType()
    }
}
