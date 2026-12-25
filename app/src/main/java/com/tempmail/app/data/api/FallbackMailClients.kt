package com.tempmail.app.data.api

import com.tempmail.app.model.EmailParticipant
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MailProvider
import com.tempmail.app.model.MessageDetail
import com.tempmail.app.model.MessageSummary
import com.tempmail.app.model.TempAccount
import com.tempmail.app.util.EmailContentHelper
import com.tempmail.app.util.RandomCredentialsGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

interface FallbackMailClient {
    val provider: MailProvider
    fun supportedDomains(): List<MailDomain>
    suspend fun createAccount(customLocalPart: String?, selectedDomain: String?): TempAccount
    suspend fun fetchMessages(account: TempAccount): List<MessageSummary>
    suspend fun fetchMessageDetail(account: TempAccount, messageId: String): MessageDetail
    suspend fun deleteMessage(account: TempAccount, messageId: String)
}

class GuerrillaMailClient(
    private val okHttpClient: OkHttpClient,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    },
) : FallbackMailClient {

    override val provider: MailProvider = MailProvider.GUERRILLA_MAIL

    override fun supportedDomains(): List<MailDomain> = KNOWN_DOMAINS.map { domain ->
        MailDomain(
            id = "guerrilla:$domain",
            domain = domain,
            isActive = true,
            isPrivate = false,
            provider = provider,
        )
    }

    override suspend fun createAccount(
        customLocalPart: String?,
        selectedDomain: String?,
    ): TempAccount = withContext(Dispatchers.IO) {
        val initUrl = BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("f", "get_email_address")
            .addQueryParameter("lang", "en")
            .addQueryParameter("ip", "127.0.0.1")
            .addQueryParameter("agent", USER_AGENT)
            .build()

        val initObj = executeGetJson(initUrl)
        var sidToken = initObj.stringField("sid_token")
        var emailAddress = initObj.stringField("email_addr")
        val timestampSeconds = initObj.longField("email_timestamp")

        if (sidToken.isBlank() || emailAddress.isBlank()) {
            throw IOException("Guerrilla Mail did not return a valid email address.")
        }

        val desiredLocal = if (!customLocalPart.isNullOrBlank()) {
            val sanitized = RandomCredentialsGenerator.sanitizeLocalPart(customLocalPart)
            if (sanitized.length < 3) {
                throw IllegalArgumentException(
                    "Username must be at least 3 valid characters (letters, numbers, ., _, -).",
                )
            }
            sanitized
        } else {
            null
        }

        if (desiredLocal != null) {
            val setUserUrl = BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("f", "set_email_user")
                .addQueryParameter("email_user", desiredLocal)
                .addQueryParameter("lang", "en")
                .addQueryParameter("sid_token", sidToken)
                .build()
            val setObj = executeGetJson(setUserUrl)
            val updatedSid = setObj.stringField("sid_token")
            val updatedEmail = setObj.stringField("email_addr")
            if (updatedSid.isNotBlank()) sidToken = updatedSid
            if (updatedEmail.isNotBlank()) emailAddress = updatedEmail
        }

        if (!selectedDomain.isNullOrBlank() && emailAddress.contains("@")) {
            val localPart = emailAddress.substringBefore("@")
            emailAddress = "$localPart@${selectedDomain.trim()}"
        }

        TempAccount(
            id = "guerrilla:$emailAddress",
            address = emailAddress,
            password = "",
            token = sidToken,
            createdAt = formatEpochSeconds(timestampSeconds),
            provider = provider,
        )
    }

    override suspend fun fetchMessages(account: TempAccount): List<MessageSummary> =
        withContext(Dispatchers.IO) {
            val url = BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("f", "get_email_list")
                .addQueryParameter("offset", "0")
                .addQueryParameter("sid_token", account.token)
                .build()
            val root = executeGetJson(url)
            val listElement = root["list"] as? JsonArray ?: return@withContext emptyList()
            listElement.mapNotNull { item ->
                val obj = item as? JsonObject ?: return@mapNotNull null
                val id = obj.stringField("mail_id")
                if (id.isBlank()) return@mapNotNull null
                val from = parseFromHeader(obj.stringField("mail_from"))
                val subject = obj.stringField("mail_subject").ifBlank { "(No subject)" }
                if (from.address.equals("no-reply@guerrillamail.com", ignoreCase = true) ||
                    subject.contains("Welcome to Guerrilla Mail", ignoreCase = true)
                ) {
                    return@mapNotNull null
                }
                val excerpt = obj.stringField("mail_excerpt")
                val readFlag = obj.stringField("mail_read")
                val hasAtt = obj.stringField("att")
                val size = obj.longField("mail_size")
                val createdAt = formatEpochSeconds(obj.longField("mail_timestamp"))
                    .ifBlank { obj.stringField("mail_date") }
                MessageSummary(
                    id = id,
                    from = from,
                    to = listOf(EmailParticipant(name = "", address = account.address)),
                    subject = subject,
                    intro = excerpt,
                    seen = readFlag == "1" || readFlag.equals("true", ignoreCase = true),
                    hasAttachments = hasAtt == "1" || hasAtt.equals("true", ignoreCase = true),
                    sizeBytes = size,
                    createdAt = createdAt,
                )
            }
        }

    override suspend fun fetchMessageDetail(
        account: TempAccount,
        messageId: String,
    ): MessageDetail = withContext(Dispatchers.IO) {
        val url = BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("f", "fetch_email")
            .addQueryParameter("email_id", messageId)
            .addQueryParameter("sid_token", account.token)
            .build()
        val obj = executeGetJson(url, sidToken = account.token)
        val id = obj.stringField("mail_id").ifBlank { messageId }
        val from = parseFromHeader(obj.stringField("mail_from"))
        val recipient = obj.stringField("mail_recipient").ifBlank { account.address }
        val subject = obj.stringField("mail_subject").ifBlank { "(No subject)" }
        val rawBody = sequenceOf(
            obj.stringField("mail_body"),
            obj.stringField("html"),
            obj.stringField("mail_text"),
            obj.stringField("text"),
            obj.stringField("mail_excerpt"),
        ).firstOrNull { it.isNotBlank() }.orEmpty()
        val looksLikeHtml = rawBody.contains("<") && rawBody.contains(">")
        val htmlBody = if (looksLikeHtml) rawBody else ""
        val textBody = if (looksLikeHtml) {
            EmailContentHelper.htmlToPlainText(rawBody).ifBlank { rawBody }
        } else {
            rawBody
        }
        val createdAt = formatEpochSeconds(obj.longField("mail_timestamp"))
            .ifBlank { obj.stringField("mail_date") }
        MessageDetail(
            id = id,
            from = from,
            to = listOf(EmailParticipant(name = "", address = recipient)),
            cc = emptyList(),
            subject = subject,
            textBody = textBody,
            htmlBody = htmlBody,
            seen = true,
            hasAttachments = false,
            attachments = emptyList(),
            sizeBytes = obj.longField("mail_size"),
            createdAt = createdAt,
        )
    }

    override suspend fun deleteMessage(account: TempAccount, messageId: String): Unit =
        withContext(Dispatchers.IO) {
            val url = BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("f", "del_email")
                .addQueryParameter("email_ids[]", messageId)
                .addQueryParameter("sid_token", account.token)
                .build()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Cookie", "PHPSESSID=${account.token}")
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Connection hiccup—retrying automatically...")
                }
            }
        }

    private fun executeGetJson(url: okhttp3.HttpUrl, sidToken: String? = null): JsonObject {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
        if (!sidToken.isNullOrBlank()) {
            requestBuilder.header("Cookie", "PHPSESSID=$sidToken")
        }
        okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Connection hiccup—retrying automatically...")
            }
            val bodyString = response.body?.string()
                ?: throw IOException("Message is no longer available or expired.")
            val element = try {
                json.parseToJsonElement(bodyString)
            } catch (_: Exception) {
                throw IOException("Message is no longer available or expired.")
            }
            return element as? JsonObject
                ?: throw IOException("Message is no longer available or expired.")
        }
    }

    companion object {
        const val BASE_URL = "https://api.guerrillamail.com/ajax.php"
        private const val USER_AGENT = "TempMailAndroid/1.0"

        val KNOWN_DOMAINS = listOf(
            "guerrillamailblock.com",
            "sharklasers.com",
            "guerrillamail.info",
            "grr.la",
            "guerrillamail.biz",
            "guerrillamail.com",
            "guerrillamail.de",
            "guerrillamail.net",
            "guerrillamail.org",
            "guerrillamail.me",
            "spam4.me",
        )
    }
}

class MaildropClient(
    private val okHttpClient: OkHttpClient,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    },
) : FallbackMailClient {

    override val provider: MailProvider = MailProvider.MAILDROP

    override fun supportedDomains(): List<MailDomain> = listOf(
        MailDomain(
            id = "maildrop:$DOMAIN",
            domain = DOMAIN,
            isActive = true,
            isPrivate = false,
            provider = provider,
        ),
    )

    override suspend fun createAccount(
        customLocalPart: String?,
        selectedDomain: String?,
    ): TempAccount = withContext(Dispatchers.IO) {
        val localPart = if (!customLocalPart.isNullOrBlank()) {
            val sanitized = RandomCredentialsGenerator.sanitizeLocalPart(customLocalPart)
            if (sanitized.length < 3) {
                throw IllegalArgumentException(
                    "Username must be at least 3 valid characters (letters, numbers, ., _, -).",
                )
            }
            sanitized
        } else {
            RandomCredentialsGenerator.generateLocalPart()
        }

        // Verify Maildrop API is reachable before persisting the account.
        val pingBody = buildJsonObject {
            put("query", "query { ping(message: \"ok\") }")
        }
        val pingResponse = executeGraphQl(pingBody)
        val data = pingResponse["data"] as? JsonObject
        if (data == null || data.stringField("ping").isBlank()) {
            throw IOException("Maildrop API returned an unexpected response.")
        }

        val address = "$localPart@$DOMAIN"
        TempAccount(
            id = "maildrop:$localPart",
            address = address,
            password = "",
            token = localPart,
            createdAt = formatEpochSeconds(System.currentTimeMillis() / 1000L),
            provider = provider,
        )
    }

    override suspend fun fetchMessages(account: TempAccount): List<MessageSummary> =
        withContext(Dispatchers.IO) {
            val mailbox = resolveMailbox(account)
            val payload = buildJsonObject {
                put(
                    "query",
                    "query Inbox(\$mailbox: String!) { inbox(mailbox: \$mailbox) { id headerfrom subject date } }",
                )
                put(
                    "variables",
                    buildJsonObject {
                        put("mailbox", mailbox)
                    },
                )
            }
            val root = executeGraphQl(payload)
            val data = root["data"] as? JsonObject ?: return@withContext emptyList()
            val inbox = data["inbox"] as? JsonArray ?: return@withContext emptyList()
            inbox.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val id = obj.stringField("id")
                if (id.isBlank()) return@mapNotNull null
                val from = parseFromHeader(obj.stringField("headerfrom"))
                val subject = obj.stringField("subject").ifBlank { "(No subject)" }
                MessageSummary(
                    id = id,
                    from = from,
                    to = listOf(EmailParticipant(name = "", address = account.address)),
                    subject = subject,
                    intro = "",
                    seen = false,
                    hasAttachments = false,
                    sizeBytes = 0L,
                    createdAt = obj.stringField("date"),
                )
            }
        }

    override suspend fun fetchMessageDetail(
        account: TempAccount,
        messageId: String,
    ): MessageDetail = withContext(Dispatchers.IO) {
        val mailbox = resolveMailbox(account)
        val payload = buildJsonObject {
            put(
                "query",
                "query Msg(\$mailbox: String!, \$id: String!) { message(mailbox: \$mailbox, id: \$id) { id headerfrom subject date html data } }",
            )
            put(
                "variables",
                buildJsonObject {
                    put("mailbox", mailbox)
                    put("id", messageId)
                },
            )
        }
        val root = executeGraphQl(payload)
        val data = root["data"] as? JsonObject
        val msg = data?.get("message") as? JsonObject
            ?: throw IOException("Message is no longer available or expired.")
        val rawHtml = msg.stringField("html").trim()
        val rawData = msg.stringField("data").trim()
        val extractedFromRaw = extractPlainBodyFromRawEmail(rawData)
        val combinedSource = rawHtml.ifBlank { extractedFromRaw.ifBlank { rawData } }
        val looksLikeHtml = combinedSource.contains("<") && combinedSource.contains(">")
        val htmlBody = if (looksLikeHtml) combinedSource else ""
        val textBody = when {
            looksLikeHtml -> EmailContentHelper.htmlToPlainText(combinedSource).ifBlank { extractedFromRaw.ifBlank { combinedSource } }
            rawHtml.isNotBlank() -> rawHtml
            extractedFromRaw.isNotBlank() -> extractedFromRaw
            else -> rawData
        }
        MessageDetail(
            id = msg.stringField("id").ifBlank { messageId },
            from = parseFromHeader(msg.stringField("headerfrom")),
            to = listOf(EmailParticipant(name = "", address = account.address)),
            cc = emptyList(),
            subject = msg.stringField("subject").ifBlank { "(No subject)" },
            textBody = textBody,
            htmlBody = htmlBody,
            seen = true,
            hasAttachments = false,
            attachments = emptyList(),
            sizeBytes = rawData.toByteArray().size.toLong(),
            createdAt = msg.stringField("date"),
        )
    }

    override suspend fun deleteMessage(account: TempAccount, messageId: String): Unit =
        withContext(Dispatchers.IO) {
            val mailbox = resolveMailbox(account)
            val payload = buildJsonObject {
                put(
                    "query",
                    "mutation Del(\$mailbox: String!, \$id: String!) { delete(mailbox: \$mailbox, id: \$id) }",
                )
                put(
                    "variables",
                    buildJsonObject {
                        put("mailbox", mailbox)
                        put("id", messageId)
                    },
                )
            }
            executeGraphQl(payload)
        }

    private fun extractPlainBodyFromRawEmail(raw: String): String {
        if (raw.isBlank()) return ""
        val normalized = raw.replace("\r\n", "\n")
        val separatorIndex = normalized.indexOf("\n\n")
        return if (separatorIndex >= 0 && separatorIndex + 2 < normalized.length) {
            normalized.substring(separatorIndex + 2).trim()
        } else {
            normalized.trim()
        }
    }

    private fun resolveMailbox(account: TempAccount): String {
        return account.token.ifBlank { account.address.substringBefore("@") }
    }

    private fun executeGraphQl(payload: JsonObject): JsonObject {
        val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(GRAPHQL_URL)
            .post(body)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Connection hiccup—retrying automatically...")
            }
            val bodyString = response.body?.string()
                ?: throw IOException("Message is no longer available or expired.")
            val root = try {
                json.parseToJsonElement(bodyString).jsonObject
            } catch (_: Exception) {
                throw IOException("Message is no longer available or expired.")
            }
            val errors = root["errors"] as? JsonArray
            if (!errors.isNullOrEmpty()) {
                throw IOException("Message is no longer available or expired.")
            }
            return root
        }
    }

    companion object {
        const val GRAPHQL_URL = "https://api.maildrop.cc/graphql"
        const val DOMAIN = "maildrop.cc"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

private fun JsonObject.stringField(key: String): String {
    val element: JsonElement = this[key] ?: return ""
    if (element is JsonNull) return ""
    return (element as? JsonPrimitive)?.contentOrNull ?: ""
}

private fun JsonObject.longField(key: String): Long {
    val raw = stringField(key).trim()
    return raw.toLongOrNull() ?: 0L
}

private fun formatEpochSeconds(epochSeconds: Long): String {
    if (epochSeconds <= 0L) return ""
    val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date(epochSeconds * 1000L))
}

internal fun parseFromHeader(raw: String): EmailParticipant {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return EmailParticipant(name = "", address = "")
    val match = Regex("""^(.*?)<([^>]+)>$""").find(trimmed)
    return if (match != null) {
        val name = match.groupValues[1].trim().trim('"')
        val address = match.groupValues[2].trim()
        EmailParticipant(name = name, address = address)
    } else {
        EmailParticipant(name = "", address = trimmed)
    }
}
