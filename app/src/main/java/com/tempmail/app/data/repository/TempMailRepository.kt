package com.tempmail.app.data.repository

import com.tempmail.app.data.api.AccountCredentialsRequest
import com.tempmail.app.data.api.AttachmentDto
import com.tempmail.app.data.api.DomainDto
import com.tempmail.app.data.api.FallbackMailClient
import com.tempmail.app.data.api.MailTmApi
import com.tempmail.app.data.api.MaildropClient
import com.tempmail.app.data.api.MessageDetailDto
import com.tempmail.app.data.api.MessageSummaryDto
import com.tempmail.app.data.api.ParticipantDto
import com.tempmail.app.data.api.TempMailIoClient
import com.tempmail.app.data.api.TempMailPlusClient
import android.util.Base64
import com.tempmail.app.data.local.AccountStorage
import com.tempmail.app.model.AddressHistoryEntry
import com.tempmail.app.model.EmailParticipant
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MailProvider
import com.tempmail.app.model.MessageAttachment
import com.tempmail.app.model.MessageDetail
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.model.SavedHistoryMessage
import com.tempmail.app.model.TempAccount
import com.tempmail.app.util.EmailContentHelper
import com.tempmail.app.util.RandomCredentialsGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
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
    private val maildropClient: FallbackMailClient = MaildropClient(okHttpClient),
    private val tempMailIoClient: FallbackMailClient = TempMailIoClient(okHttpClient),
    private val tempMailPlusClient: FallbackMailClient = TempMailPlusClient(okHttpClient),
) {

    @Volatile
    private var activeAccount: TempAccount? = loadNormalizedCachedAccount()

    private fun loadNormalizedCachedAccount(): TempAccount? {
        val stored = storage.getAccount() ?: return null
        val domain = stored.address.substringAfter("@", "").trim().lowercase()
        if (domain in RETIRED_GUERRILLA_DOMAINS) {
            storage.clearAccount()
            storage.clearDeletedMessageIds()
            return null
        }
        return normalizeAccountProvider(stored)
    }

    fun getCachedAccount(): TempAccount? {
        val current = activeAccount ?: loadNormalizedCachedAccount()
        activeAccount = current
        return current
    }

    private fun normalizeAccountProvider(account: TempAccount): TempAccount {
        val domain = account.address.substringAfter("@", "").trim().lowercase()
        val resolvedProvider = when {
            domain == MaildropClient.DOMAIN.lowercase() -> MailProvider.MAILDROP
            domain in TEMP_MAIL_IO_DOMAIN_SET -> MailProvider.TEMP_MAIL_IO
            domain in TEMPMAIL_PLUS_DOMAIN_SET -> MailProvider.TEMPMAIL_PLUS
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

    fun isNotificationsEnabled(): Boolean = storage.isNotificationsEnabled()

    fun setNotificationsEnabled(enabled: Boolean) {
        storage.setNotificationsEnabled(enabled)
    }

    fun getActiveTag(): String = storage.getActiveTag()

    fun setActiveTag(tag: String) {
        storage.setActiveTag(tag)
    }

    fun loadAddressHistory(): List<AddressHistoryEntry> {
        val now = System.currentTimeMillis()
        val raw = storage.getAddressHistoryJson()
        val parsed = try {
            val arr = historyJson.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
            arr.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val address = obj["address"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (address.isBlank()) return@mapNotNull null
                val expiresAt = obj["expiresAtMillis"]?.jsonPrimitive?.longOrNull ?: 0L
                if (expiresAt in 1..now) return@mapNotNull null
                val msgs = (obj["messages"] as? JsonArray)?.mapNotNull { mEl ->
                    val m = mEl as? JsonObject ?: return@mapNotNull null
                    SavedHistoryMessage(
                        id = m["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        fromName = m["fromName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        fromAddress = m["fromAddress"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        subject = m["subject"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        preview = m["preview"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        otpCode = m["otpCode"]?.jsonPrimitive?.contentOrNull,
                        createdAt = m["createdAt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    )
                } ?: emptyList()
                AddressHistoryEntry(
                    address = address,
                    provider = MailProvider.fromId(obj["provider"]?.jsonPrimitive?.contentOrNull),
                    accountId = obj["accountId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    password = obj["password"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    token = obj["token"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    createdAt = obj["createdAt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    savedAtMillis = obj["savedAtMillis"]?.jsonPrimitive?.longOrNull ?: now,
                    expiresAtMillis = if (expiresAt > 0L) expiresAt else now + HISTORY_TTL_MILLIS,
                    tag = obj["tag"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    messages = msgs,
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
        if (parsed.size < 100 && raw != serializeHistory(parsed)) {
            storage.setAddressHistoryJson(serializeHistory(parsed))
        }
        return parsed.sortedByDescending { it.savedAtMillis }
    }

    fun saveAddressHistory(entries: List<AddressHistoryEntry>) {
        val now = System.currentTimeMillis()
        val pruned = entries
            .filter { it.expiresAtMillis > now }
            .sortedByDescending { it.savedAtMillis }
            .take(MAX_HISTORY_ENTRIES)
        storage.setAddressHistoryJson(serializeHistory(pruned))
    }

    private fun serializeHistory(entries: List<AddressHistoryEntry>): String {
        val arr = buildJsonArray {
            entries.forEach { entry ->
                add(
                    buildJsonObject {
                        put("address", entry.address)
                        put("provider", entry.provider.id)
                        put("accountId", entry.accountId)
                        put("password", entry.password)
                        put("token", entry.token)
                        put("createdAt", entry.createdAt)
                        put("savedAtMillis", entry.savedAtMillis)
                        put("expiresAtMillis", entry.expiresAtMillis)
                        put("tag", entry.tag)
                        put(
                            "messages",
                            buildJsonArray {
                                entry.messages.forEach { m ->
                                    add(
                                        buildJsonObject {
                                            put("id", m.id)
                                            put("fromName", m.fromName)
                                            put("fromAddress", m.fromAddress)
                                            put("subject", m.subject)
                                            put("preview", m.preview)
                                            if (m.otpCode != null) put("otpCode", m.otpCode)
                                            put("createdAt", m.createdAt)
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }
        return arr.toString()
    }

    fun restoreAccountFromHistory(entry: AddressHistoryEntry): TempAccount {
        val account = TempAccount(
            id = entry.accountId,
            address = entry.address,
            password = entry.password,
            token = entry.token,
            createdAt = entry.createdAt,
            provider = entry.provider,
        )
        storage.setActiveTag(entry.tag)
        return commitActiveSession(account, resetDeletedIds = false)
    }

    fun clearSession() {
        activeAccount = null
        storage.clearAccount()
        storage.clearDeletedMessageIds()
        storage.setActiveTag("")
    }

    fun startOrExtendSession(durationMinutes: Int = getSessionDurationMinutes()): Long {
        val safeMinutes = if (durationMinutes >= 30) 30 else 10
        storage.setSessionDurationMinutes(safeMinutes)
        val expiry = System.currentTimeMillis() + safeMinutes * 60_000L
        storage.setSessionExpiryMillis(expiry)
        return expiry
    }

    fun extendSessionBy(extraMinutes: Int = 10): Long {
        val now = System.currentTimeMillis()
        val base = storage.getSessionExpiryMillis().coerceAtLeast(now)
        val expiry = (base + extraMinutes * 60_000L).coerceAtMost(now + 60 * 60_000L)
        storage.setSessionExpiryMillis(expiry)
        return expiry
    }

    fun setSessionExpiryMillis(expiryMillis: Long) {
        storage.setSessionExpiryMillis(expiryMillis)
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

        return maildropClient.supportedDomains() +
            tempMailIoClient.supportedDomains() +
            tempMailPlusClient.supportedDomains() +
            mailTmDomains
    }

    suspend fun switchDomainKeepUsername(currentAddress: String): TempAccount {
        val localPart = currentAddress.substringBefore("@", "")
            .takeIf { it.length >= 3 }
            ?: RandomCredentialsGenerator.generateLocalPart()
        val currentDomain = currentAddress.substringAfter("@", "").trim().lowercase()
        val domainPool = (
            maildropClient.supportedDomains() +
                tempMailIoClient.supportedDomains() +
                tempMailPlusClient.supportedDomains()
            )
            .map { it.domain }
            .distinct()
        val candidates = domainPool.filter { it.lowercase() != currentDomain }.ifEmpty { domainPool }
        val pickedDomain = candidates.randomOrNull()
        return createNewAccount(
            customLocalPart = localPart,
            selectedDomain = pickedDomain,
        )
    }

    suspend fun shuffleRandomAccount(currentDomain: String? = null): TempAccount {
        val localPart = RandomCredentialsGenerator.generateLocalPart()
        val domainPool = (
            maildropClient.supportedDomains() +
                tempMailIoClient.supportedDomains() +
                tempMailPlusClient.supportedDomains()
            )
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

                lowerDomain in TEMP_MAIL_IO_DOMAIN_SET || tempMailIoClient.supportedDomains().any {
                    it.domain.equals(normalizedDomain, ignoreCase = true)
                } -> {
                    try {
                        tempMailIoClient.createAccount(sanitizedCustomLocal, normalizedDomain)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        createWithAutoFallback(sanitizedCustomLocal)
                    }
                }

                lowerDomain in TEMPMAIL_PLUS_DOMAIN_SET || tempMailPlusClient.supportedDomains().any {
                    it.domain.equals(normalizedDomain, ignoreCase = true)
                } -> {
                    try {
                        tempMailPlusClient.createAccount(sanitizedCustomLocal, normalizedDomain)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        createWithAutoFallback(sanitizedCustomLocal)
                    }
                }

                else -> {
                    try {
                        createMailTmAccount(sanitizedCustomLocal, normalizedDomain)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        createWithAutoFallback(sanitizedCustomLocal)
                    }
                }
            }
            return commitActiveSession(newAccount, resetDeletedIds = true)
        }

        val account = createWithAutoFallback(sanitizedCustomLocal)
        return commitActiveSession(account, resetDeletedIds = true)
    }

    private suspend fun createWithAutoFallback(sanitizedCustomLocal: String?): TempAccount {
        // 1. Primary: Maildrop (verified fast & full-body)
        try {
            return maildropClient.createAccount(sanitizedCustomLocal, MaildropClient.DOMAIN)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Try next provider
        }

        // 2. Backup: temp-mail.io (7 fresh public domains, full text/html body)
        try {
            return tempMailIoClient.createAccount(sanitizedCustomLocal, selectedDomain = null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Try next provider
        }

        // 3. Backup: tempmail.plus (9 clean domains including mailto.plus & chitthi.in)
        try {
            return tempMailPlusClient.createAccount(sanitizedCustomLocal, selectedDomain = null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Try next provider
        }

        // 4. Backup: mail.tm (when domains are available)
        try {
            return createMailTmAccount(sanitizedCustomLocal, selectedDomain = null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw IOException("Connection hiccup—retrying automatically...")
        }
    }

    private suspend fun fetchMailTmActiveDomains(): List<MailDomain> {
        val response = api.getDomains(page = 1)
        val domains = response.members
            .map { it.toDomain() }
            .filter { it.isActive && !it.isPrivate && it.domain.isNotBlank() }
        if (domains.isEmpty()) {
            throw IOException("Connection hiccup—retrying automatically...")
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
            throw IOException(parseHttpError(e, "Connection hiccup—retrying automatically..."))
        }

        val tokenResponse = try {
            api.createToken(credentials)
        } catch (e: HttpException) {
            throw IOException(parseHttpError(e, "Connection hiccup—retrying automatically..."))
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
            MailProvider.MAILDROP -> maildropClient.fetchMessages(account)
            MailProvider.TEMP_MAIL_IO -> tempMailIoClient.fetchMessages(account)
            MailProvider.TEMPMAIL_PLUS -> tempMailPlusClient.fetchMessages(account)
            MailProvider.MAIL_TM -> executeWithTokenRefresh(account) { token ->
                api.getMessages(authorization = bearer(token), page = 1)
                    .members
                    .filterNot { it.isDeleted }
                    .map { it.toDomain() }
            }
        }
        val deletedIds = storage.getDeletedMessageIds()
        return rawMessages.filterNot { it.id in deletedIds }
    }

    suspend fun fetchMessageDetail(messageId: String): MessageDetail {
        val account = getOrCreateAccount()
        return try {
            when (account.provider) {
                MailProvider.MAILDROP -> maildropClient.fetchMessageDetail(account, messageId)
                MailProvider.TEMP_MAIL_IO -> tempMailIoClient.fetchMessageDetail(account, messageId)
                MailProvider.TEMPMAIL_PLUS -> tempMailPlusClient.fetchMessageDetail(account, messageId)
                MailProvider.MAIL_TM -> executeWithTokenRefresh(account) { token ->
                    api.getMessageDetail(authorization = bearer(token), messageId = messageId).toDomain()
                }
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
        storage.addDeletedMessageId(messageId)
        val account = getOrCreateAccount()
        try {
            when (account.provider) {
                MailProvider.MAILDROP -> maildropClient.deleteMessage(account, messageId)
                MailProvider.TEMP_MAIL_IO -> tempMailIoClient.deleteMessage(account, messageId)
                MailProvider.TEMPMAIL_PLUS -> tempMailPlusClient.deleteMessage(account, messageId)
                MailProvider.MAIL_TM -> executeWithTokenRefresh(account) { token ->
                    val response = api.deleteMessage(
                        authorization = bearer(token),
                        messageId = messageId,
                    )
                    if (response.code() == 401) {
                        throw HttpException(response)
                    }
                }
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
            throw IOException("Attachment downloads are not available for this message.")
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
                    throw IOException("Unable to download attachment right now.")
                }
                val body = res.body ?: throw IOException("Unable to download attachment right now.")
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
                throw IOException(parseHttpError(e, "Connection hiccup—retrying automatically..."))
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
                clearSession()
                return createNewAccount()
            }
            throw IOException(parseHttpError(e, "Connection hiccup—retrying automatically..."))
        }
        val updated = account.copy(token = tokenResponse.token)
        return commitActiveSession(updated)
    }

    private fun parseHttpError(exception: HttpException, fallback: String): String {
        return when (exception.code()) {
            422 -> "This address is already taken or invalid. Try a different username."
            429 -> "Too many requests right now. Please wait a moment and try again."
            404 -> "Message is no longer available or expired."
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

    companion object {
        const val HISTORY_TTL_MILLIS = 30 * 60_000L
        const val MAX_HISTORY_ENTRIES = 20
        private val historyJson = Json { ignoreUnknownKeys = true }
        val MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json".toMediaType()
        val TEMP_MAIL_IO_DOMAIN_SET: Set<String> = TempMailIoClient.KNOWN_DOMAINS
            .map { it.lowercase() }
            .toSet()
        val TEMPMAIL_PLUS_DOMAIN_SET: Set<String> = TempMailPlusClient.KNOWN_DOMAINS
            .map { it.lowercase() }
            .toSet()
        val RETIRED_GUERRILLA_DOMAINS: Set<String> = setOf(
            "guerrillamail.de",
            "sharklasers.com",
            "grr.la",
            "guerrillamail.com",
            "guerrillamailblock.com",
            "guerrillamail.info",
            "guerrillamail.biz",
            "guerrillamail.net",
            "guerrillamail.org",
            "pokemail.net",
            "spam4.me",
        )
    }
}
