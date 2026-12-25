package com.tempmail.app.data.repository

import com.tempmail.app.data.api.AccountCredentialsRequest
import com.tempmail.app.data.api.AttachmentDto
import com.tempmail.app.data.api.DomainDto
import com.tempmail.app.data.api.FallbackMailClient
import com.tempmail.app.data.api.GuerrillaMailClient
import com.tempmail.app.data.api.MailTmApi
import com.tempmail.app.data.api.MaildropClient
import com.tempmail.app.data.api.MessageDetailDto
import com.tempmail.app.data.api.MessageSummaryDto
import com.tempmail.app.data.api.ParticipantDto
import com.tempmail.app.data.local.AccountStorage
import com.tempmail.app.model.EmailParticipant
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MailProvider
import com.tempmail.app.model.MessageAttachment
import com.tempmail.app.model.MessageDetail
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.model.TempAccount
import com.tempmail.app.util.EmailContentHelper
import com.tempmail.app.util.RandomCredentialsGenerator
import kotlinx.coroutines.CancellationException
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
    private val guerrillaMailClient: FallbackMailClient = GuerrillaMailClient(okHttpClient),
    private val maildropClient: FallbackMailClient = MaildropClient(okHttpClient),
) {

    @Volatile
    private var activeAccount: TempAccount? = storage.getAccount()?.let { normalizeAccountProvider(it) }

    fun getCachedAccount(): TempAccount? {
        val current = activeAccount ?: storage.getAccount()?.let { normalizeAccountProvider(it) }
        activeAccount = current
        return current
    }

    private fun normalizeAccountProvider(account: TempAccount): TempAccount {
        val domain = account.address.substringAfter("@", "").trim().lowercase()
        val resolvedProvider = when {
            domain == MaildropClient.DOMAIN.lowercase() -> MailProvider.MAILDROP
            domain in GUERRILLA_DOMAIN_SET -> MailProvider.GUERRILLA_MAIL
            else -> account.provider
        }
        return if (resolvedProvider == account.provider) account else account.copy(provider = resolvedProvider)
    }

    private fun commitActiveSession(account: TempAccount, resetDeletedIds: Boolean = false): TempAccount {
        val normalized = normalizeAccountProvider(account)
        if (resetDeletedIds) {
            storage.clearDeletedMessageIds()
        }
        activeAccount = normalized
        storage.saveAccount(normalized)
        return normalized
    }

    fun isDarkModeOverride(): Boolean? = storage.isDarkModeOverride()

    fun setDarkModeOverride(enabled: Boolean?) {
        storage.setDarkModeOverride(enabled)
    }

    fun getSessionExpiryMillis(): Long = storage.getSessionExpiryMillis()

    fun getSessionDurationMinutes(): Int = storage.getSessionDurationMinutes()

    fun isPremiumPreview(): Boolean = storage.isPremiumPreview()

    fun setPremiumPreview(enabled: Boolean) {
        storage.setPremiumPreview(enabled)
        val duration = if (enabled) 30 else 10
        storage.setSessionDurationMinutes(duration)
    }

    fun isHapticsEnabled(): Boolean = storage.isHapticsEnabled()

    fun setHapticsEnabled(enabled: Boolean) {
        storage.setHapticsEnabled(enabled)
    }

    fun clearSession() {
        activeAccount = null
        storage.clearAccount()
        storage.clearDeletedMessageIds()
    }

    fun startOrExtendSession(durationMinutes: Int = getSessionDurationMinutes()): Long {
        val safeMinutes = if (durationMinutes >= 30) 30 else 10
        storage.setSessionDurationMinutes(safeMinutes)
        val expiry = System.currentTimeMillis() + safeMinutes * 60_000L
        storage.setSessionExpiryMillis(expiry)
        return expiry
    }

    fun ensureActiveSessionExpiry(): Long {
        val current = storage.getSessionExpiryMillis()
        if (current > 0L) return current
        return startOrExtendSession(storage.getSessionDurationMinutes())
    }

    suspend fun getOrCreateAccount(): TempAccount {
        return getCachedAccount() ?: createNewAccount()
    }

    suspend fun fetchActiveDomains(): List<MailDomain> {
        val mailTmDomains = try {
            fetchMailTmActiveDomains()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

        if (mailTmDomains.isNotEmpty()) {
            return mailTmDomains
        }

        return guerrillaMailClient.supportedDomains() + maildropClient.supportedDomains()
    }

    suspend fun shuffleRandomAccount(currentDomain: String? = null): TempAccount {
        val localPart = RandomCredentialsGenerator.generateLocalPart()
        val domainPool = (guerrillaMailClient.supportedDomains() + maildropClient.supportedDomains())
            .map { it.domain }
            .distinct()
        val normalizedCurrent = currentDomain?.trim()?.lowercase()
        val candidates = domainPool.filter { it.lowercase() != normalizedCurrent }.ifEmpty { domainPool }
        val pickedDomain = candidates.randomOrNull()
        return createNewAccount(
            customLocalPart = localPart,
            selectedDomain = pickedDomain,
        )
    }

    suspend fun createNewAccount(
        customLocalPart: String? = null,
        selectedDomain: String? = null,
    ): TempAccount {
        val sanitizedCustomLocal = if (!customLocalPart.isNullOrBlank()) {
            val sanitized = RandomCredentialsGenerator.sanitizeLocalPart(customLocalPart)
            if (sanitized.length < 3) {
                throw IllegalArgumentException("Username must be at least 3 valid characters (letters, numbers, ., _, -).")
            }
            sanitized
        } else {
            null
        }

        val normalizedDomain = selectedDomain?.trim()?.takeIf { it.isNotBlank() }
        if (normalizedDomain != null) {
            val lowerDomain = normalizedDomain.lowercase()
            val newAccount = when {
                lowerDomain == MaildropClient.DOMAIN.lowercase() -> {
                    maildropClient.createAccount(sanitizedCustomLocal, normalizedDomain)
                }

                lowerDomain in GUERRILLA_DOMAIN_SET || guerrillaMailClient.supportedDomains().any {
                    it.domain.equals(normalizedDomain, ignoreCase = true)
                } -> {
                    try {
                        guerrillaMailClient.createAccount(sanitizedCustomLocal, normalizedDomain)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Silently fall back to Maildrop on Guerrilla Mail HTTP 5xx/521 or network errors.
                        maildropClient.createAccount(sanitizedCustomLocal, MaildropClient.DOMAIN)
                    }
                }

                else -> {
                    try {
                        createMailTmAccount(sanitizedCustomLocal, normalizedDomain)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        try {
                            guerrillaMailClient.createAccount(sanitizedCustomLocal, selectedDomain = null)
                        } catch (ge: CancellationException) {
                            throw ge
                        } catch (_: Exception) {
                            maildropClient.createAccount(sanitizedCustomLocal, MaildropClient.DOMAIN)
                        }
                    }
                }
            }
            return commitActiveSession(newAccount, resetDeletedIds = true)
        }

        val errors = mutableListOf<String>()

        // 1. Primary provider: Mail.tm
        try {
            val account = createMailTmAccount(sanitizedCustomLocal, selectedDomain = null)
            return commitActiveSession(account, resetDeletedIds = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors += "mail.tm: ${e.message ?: e::class.simpleName}"
        }

        // 2. Fallback provider: Guerrilla Mail
        try {
            val account = guerrillaMailClient.createAccount(sanitizedCustomLocal, selectedDomain = null)
            return commitActiveSession(account, resetDeletedIds = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors += "Guerrilla Mail: ${e.message ?: e::class.simpleName}"
        }

        // 3. Fallback provider: Maildrop
        try {
            val account = maildropClient.createAccount(sanitizedCustomLocal, selectedDomain = null)
            return commitActiveSession(account, resetDeletedIds = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors += "Maildrop: ${e.message ?: e::class.simpleName}"
        }

        throw IOException(
            "Unable to create a disposable email address with any provider (${errors.joinToString("; ")}).",
        )
    }

    private suspend fun fetchMailTmActiveDomains(): List<MailDomain> {
        val response = api.getDomains(page = 1)
        val domains = response.members
            .map { it.toDomain() }
            .filter { it.isActive && !it.isPrivate && it.domain.isNotBlank() }
        if (domains.isEmpty()) {
            throw IOException("No active mail.tm domains are currently available.")
        }
        return domains
    }

    private suspend fun createMailTmAccount(
        customLocalPart: String?,
        selectedDomain: String?,
    ): TempAccount {
        val domainName = selectedDomain ?: fetchMailTmActiveDomains().first().domain
        val localPart = customLocalPart ?: RandomCredentialsGenerator.generateLocalPart()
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

        return TempAccount(
            id = accountDto.id,
            address = accountDto.address.ifBlank { address },
            password = password,
            token = tokenResponse.token,
            createdAt = accountDto.createdAt,
            provider = MailProvider.MAIL_TM,
        )
    }

    suspend fun fetchMessages(): List<MessageSummary> {
        val account = getOrCreateAccount()
        val rawMessages = when (account.provider) {
            MailProvider.MAIL_TM -> executeWithTokenRefresh(account) { token ->
                api.getMessages(authorization = bearer(token), page = 1)
                    .members
                    .filterNot { it.isDeleted }
                    .map { it.toDomain() }
            }

            MailProvider.GUERRILLA_MAIL -> {
                try {
                    guerrillaMailClient.fetchMessages(account)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Seamlessly switch to Maildrop on Guerrilla Mail HTTP 5xx/521 errors
                    val fallbackLocal = account.address.substringBefore("@").ifBlank {
                        RandomCredentialsGenerator.generateLocalPart()
                    }
                    val fallbackAccount = maildropClient.createAccount(fallbackLocal, MaildropClient.DOMAIN)
                    val committed = commitActiveSession(fallbackAccount, resetDeletedIds = true)
                    maildropClient.fetchMessages(committed)
                }
            }

            MailProvider.MAILDROP -> maildropClient.fetchMessages(account)
        }
        return rawMessages.filterNot {
            isDefaultServerWelcome(it) || it.id in storage.getDeletedMessageIds()
        }
    }

    private fun isDefaultServerWelcome(message: MessageSummary): Boolean {
        return message.from.address.equals("no-reply@guerrillamail.com", ignoreCase = true) ||
            message.subject.contains("Welcome to Guerrilla Mail", ignoreCase = true)
    }

    suspend fun fetchMessageDetail(messageId: String): MessageDetail {
        val account = getOrCreateAccount()
        return try {
            when (account.provider) {
                MailProvider.MAIL_TM -> executeWithTokenRefresh(account) { token ->
                    api.getMessageDetail(authorization = bearer(token), messageId = messageId).toDomain()
                }

                MailProvider.GUERRILLA_MAIL -> guerrillaMailClient.fetchMessageDetail(account, messageId)
                MailProvider.MAILDROP -> maildropClient.fetchMessageDetail(account, messageId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw IOException("Message is no longer available or expired.")
        }
    }

    suspend fun markMessageSeen(messageId: String, seen: Boolean = true) {
        val account = getOrCreateAccount()
        if (account.provider != MailProvider.MAIL_TM) {
            return
        }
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
                throw IOException("Connection hiccup—retrying automatically...")
            }
        }
    }

    suspend fun deleteMessage(messageId: String) {
        // Persist deletion locally immediately so it NEVER reappears on refresh
        storage.addDeletedMessageId(messageId)
        val account = getOrCreateAccount()
        try {
            when (account.provider) {
                MailProvider.MAIL_TM -> executeWithTokenRefresh(account) { token ->
                    val response = api.deleteMessage(
                        authorization = bearer(token),
                        messageId = messageId,
                    )
                    if (response.code() == 401) {
                        throw HttpException(response)
                    }
                }

                MailProvider.GUERRILLA_MAIL -> guerrillaMailClient.deleteMessage(account, messageId)
                MailProvider.MAILDROP -> maildropClient.deleteMessage(account, messageId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep message deleted locally even if remote server fails or expires
        }
    }

    suspend fun downloadAttachment(attachment: MessageAttachment, destinationDir: File): File {
        val account = getOrCreateAccount()
        if (account.provider != MailProvider.MAIL_TM) {
            throw IOException("Attachment downloads are not supported by ${account.provider.displayName}.")
        }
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
        provider = MailProvider.MAIL_TM,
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
        val emptyPreRegex = Regex("""<pre\b[^>]*>\s*</pre>""", RegexOption.IGNORE_CASE)
        val combinedHtml = html.joinToString(separator = "\n")
            .replace(emptyPreRegex, "")
            .trim()
        val resolvedText = text
            ?.replace(emptyPreRegex, "")
            ?.trim()
            ?.takeUnless { it.isBlank() }
            ?: EmailContentHelper.htmlToPlainText(combinedHtml)
                .replace(emptyPreRegex, "")
                .trim()
                .ifBlank { combinedHtml }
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
        val GUERRILLA_DOMAIN_SET: Set<String> = GuerrillaMailClient.KNOWN_DOMAINS
            .map { it.lowercase() }
            .toSet()
    }
}
