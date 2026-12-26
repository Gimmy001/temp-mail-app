package com.tempmail.app.data.api

import com.tempmail.app.model.EmailParticipant
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MailProvider
import com.tempmail.app.model.MessageAttachment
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
import java.util.concurrent.ConcurrentHashMap

interface FallbackMailClient {
    val provider: MailProvider
    fun supportedDomains(): List<MailDomain>
    suspend fun createAccount(customLocalPart: String?, selectedDomain: String?): TempAccount
    suspend fun fetchMessages(account: TempAccount): List<MessageSummary>
    suspend fun fetchMessageDetail(account: TempAccount, messageId: String): MessageDetail
    suspend fun deleteMessage(account: TempAccount, messageId: String)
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
            throw IOException("Connection hiccup—retrying automatically...")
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
        val cleanedHtmlText = cleanHtmlToText(rawHtml)
        val extractedFromRaw = extractPlainBodyFromRawEmail(rawData)
        val cleanedRawText = cleanHtmlToText(extractedFromRaw)
        val finalTextBody = when {
            cleanedHtmlText.isNotBlank() -> cleanedHtmlText
            cleanedRawText.isNotBlank() -> cleanedRawText
            else -> extractReadableFallback(rawData)
        }
        val effectiveHtml = if (cleanedHtmlText.isNotBlank() && rawHtml.contains("<") && rawHtml.contains(">")) {
            rawHtml
        } else {
            ""
        }
        MessageDetail(
            id = msg.stringField("id").ifBlank { messageId },
            from = parseFromHeader(msg.stringField("headerfrom")),
            to = listOf(EmailParticipant(name = "", address = account.address)),
            cc = emptyList(),
            subject = msg.stringField("subject").ifBlank { "(No subject)" },
            textBody = finalTextBody,
            htmlBody = effectiveHtml,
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

    private fun cleanHtmlToText(raw: String): String {
        if (raw.isBlank()) return ""
        val stripped = EmailContentHelper.htmlToPlainText(raw)
        return stripped
            .replace(Regex("""<pre\b[^>]*>\s*</pre>""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun extractMimeAttachments(raw: String, messageId: String): List<MessageAttachment> {
        if (raw.isBlank()) return emptyList()
        val results = mutableListOf<MessageAttachment>()
        val normalized = raw.replace("\r\n", "\n")
        val sep = normalized.indexOf("\n\n")
        if (sep < 0) return emptyList()
        val headers = normalized.substring(0, sep)
        val body = normalized.substring(sep + 2)
        val boundaryMatch = Regex(
            """boundary\s*=\s*"?([^"\s;]+)"?""",
            RegexOption.IGNORE_CASE,
        ).find(headers) ?: return emptyList()
        val boundary = "--" + boundaryMatch.groupValues[1]
        val parts = body.split(boundary)
        parts.forEachIndexed { idx, part ->
            val trimmed = part.trim()
            if (trimmed.isEmpty() || trimmed == "--") return@forEachIndexed
            val partSep = trimmed.indexOf("\n\n")
            if (partSep < 0) return@forEachIndexed
            val partHeaders = trimmed.substring(0, partSep)
            val partBody = trimmed.substring(partSep + 2).trim()
            val dispMatch = Regex(
                """(?:filename|name)\s*=\s*"?([^"\r\n;]+)"?""",
                RegexOption.IGNORE_CASE,
            ).find(partHeaders)
            val isAttachment = partHeaders.contains("Content-Disposition: attachment", ignoreCase = true) ||
                dispMatch != null
            if (!isAttachment) return@forEachIndexed
            if (partHeaders.contains("multipart/", ignoreCase = true)) {
                results += extractMimeAttachments(trimmed, "$messageId-$idx")
                return@forEachIndexed
            }
            val filename = dispMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .ifBlank { "attachment_$idx" }
            val contentType = Regex(
                """Content-Type:\s*([^\s;\r\n]+)""",
                RegexOption.IGNORE_CASE,
            ).find(partHeaders)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .ifBlank { "application/octet-stream" }
            val encoding = Regex(
                """Content-Transfer-Encoding:\s*([^\s;\r\n]+)""",
                RegexOption.IGNORE_CASE,
            ).find(partHeaders)?.groupValues?.getOrNull(1)?.trim()?.lowercase().orEmpty()
            if (encoding == "base64") {
                val cleanB64 = partBody.replace(Regex("""\s+"""), "")
                if (cleanB64.isNotEmpty() && cleanB64.length <= 2_500_000) {
                    val approxBytes = (cleanB64.length * 3L) / 4L
                    results += MessageAttachment(
                        id = "${messageId}_att_$idx",
                        filename = filename,
                        contentType = contentType,
                        sizeBytes = approxBytes,
                        downloadUrl = "inline-b64:$cleanB64",
                    )
                }
            }
        }
        return results
    }

    private fun extractPlainBodyFromRawEmail(raw: String, depth: Int = 0): String {
        if (raw.isBlank() || depth > 5) return ""
        val normalized = raw.replace("\r\n", "\n")
        val separatorIndex = normalized.indexOf("\n\n")
        val headers = if (separatorIndex >= 0) normalized.substring(0, separatorIndex) else ""
        val body = if (separatorIndex >= 0 && separatorIndex + 2 < normalized.length) {
            normalized.substring(separatorIndex + 2)
        } else {
            normalized
        }

        val boundaryMatch = Regex("""boundary\s*=\s*"?([^"\s;]+)"?""", RegexOption.IGNORE_CASE)
            .find(headers)
        if (boundaryMatch != null) {
            val boundary = boundaryMatch.groupValues[1]
            val parts = body.split("--$boundary")
            var htmlCandidate = ""
            for (part in parts) {
                val trimmedPart = part.trim()
                if (trimmedPart.isEmpty() || trimmedPart == "--") continue
                val partSep = trimmedPart.indexOf("\n\n")
                if (partSep < 0) continue
                val partHeaders = trimmedPart.substring(0, partSep)
                val partBody = trimmedPart.substring(partSep + 2).trim()
                if (partHeaders.contains("multipart/", ignoreCase = true)) {
                    val nested = extractPlainBodyFromRawEmail(trimmedPart, depth + 1)
                    if (nested.isNotBlank()) return nested
                } else {
                    val decoded = decodeTransferEncoding(partBody, partHeaders)
                    if (partHeaders.contains("text/plain", ignoreCase = true)) {
                        val clean = cleanHtmlToText(decoded)
                        if (clean.isNotBlank()) return clean
                    } else if (partHeaders.contains("text/html", ignoreCase = true) && htmlCandidate.isBlank()) {
                        val clean = cleanHtmlToText(decoded)
                        if (clean.isNotBlank()) htmlCandidate = clean
                    }
                }
            }
            if (htmlCandidate.isNotBlank()) return htmlCandidate
        }

        return decodeTransferEncoding(body, headers).trim()
    }

    private fun decodeTransferEncoding(body: String, headers: String): String {
        return when {
            headers.contains("quoted-printable", ignoreCase = true) -> decodeQuotedPrintable(body)
            headers.contains("base64", ignoreCase = true) -> decodeBase64(body)
            else -> body
        }
    }

    private fun decodeBase64(input: String): String {
        return try {
            val cleaned = input.replace(Regex("\\s+"), "")
            val decoded = android.util.Base64.decode(cleaned, android.util.Base64.DEFAULT)
            String(decoded, Charsets.UTF_8)
        } catch (_: Exception) {
            input
        }
    }

    private fun decodeQuotedPrintable(input: String): String {
        val unfolded = input.replace("=\n", "")
        val bytes = ArrayList<Byte>(unfolded.length)
        var i = 0
        while (i < unfolded.length) {
            val c = unfolded[i]
            if (c == '=' && i + 2 < unfolded.length) {
                val hex = unfolded.substring(i + 1, i + 3)
                val value = hex.toIntOrNull(16)
                if (value != null) {
                    bytes.add(value.toByte())
                    i += 3
                    continue
                }
            }
            bytes.add(c.code.toByte())
            i++
        }
        return String(bytes.toByteArray(), Charsets.UTF_8)
    }

    private fun extractReadableFallback(rawData: String): String {
        val normalized = rawData.replace("\r\n", "\n")
        val sep = normalized.indexOf("\n\n")
        val candidate = if (sep >= 0 && sep + 2 < normalized.length) {
            normalized.substring(sep + 2)
        } else {
            normalized
        }
        return cleanHtmlToText(candidate)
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

class TempMailIoClient(
    private val okHttpClient: OkHttpClient,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    },
) : FallbackMailClient {

    override val provider: MailProvider = MailProvider.TEMP_MAIL_IO
    private val cachedMessages = ConcurrentHashMap<String, MessageDetail>()

    override fun supportedDomains(): List<MailDomain> = KNOWN_DOMAINS.map { domain ->
        MailDomain(
            id = "tempmailio:$domain",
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
        val domainName = selectedDomain?.trim()?.takeIf { it.isNotBlank() }
        val payload = buildJsonObject {
            if (!customLocalPart.isNullOrBlank()) {
                val sanitized = RandomCredentialsGenerator.sanitizeLocalPart(customLocalPart)
                if (sanitized.length < 3) {
                    throw IllegalArgumentException(
                        "Username must be at least 3 valid characters (letters, numbers, ., _, -).",
                    )
                }
                put("name", sanitized)
                put("domain", domainName ?: KNOWN_DOMAINS.random())
            } else if (domainName != null) {
                put("name", RandomCredentialsGenerator.generateLocalPart())
                put("domain", domainName)
            } else {
                put("min_name_length", 6)
                put("max_name_length", 10)
            }
        }

        val request = Request.Builder()
            .url("${BASE_URL}email/new")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Connection hiccup—retrying automatically...")
            }
            val bodyString = response.body?.string()
                ?: throw IOException("Connection hiccup—retrying automatically...")
            val obj = try {
                json.parseToJsonElement(bodyString).jsonObject
            } catch (_: Exception) {
                throw IOException("Connection hiccup—retrying automatically...")
            }
            val email = obj.stringField("email")
            val token = obj.stringField("token").ifBlank { email }
            if (email.isBlank()) {
                throw IOException("Connection hiccup—retrying automatically...")
            }
            TempAccount(
                id = "tempmailio:$email",
                address = email,
                password = "",
                token = token,
                createdAt = formatEpochSeconds(System.currentTimeMillis() / 1000L),
                provider = provider,
            )
        }
    }

    override suspend fun fetchMessages(account: TempAccount): List<MessageSummary> =
        withContext(Dispatchers.IO) {
            val url = "${BASE_URL}email/${account.address}/messages"
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Connection hiccup—retrying automatically...")
                }
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val element = try {
                    json.parseToJsonElement(bodyString)
                } catch (_: Exception) {
                    return@withContext emptyList()
                }
                val array = element as? JsonArray ?: return@withContext emptyList()
                array.mapNotNull { item ->
                    val obj = item as? JsonObject ?: return@mapNotNull null
                    val id = obj.stringField("id")
                    if (id.isBlank()) return@mapNotNull null
                    val from = parseFromHeader(obj.stringField("from"))
                    val subject = obj.stringField("subject").ifBlank { "(No subject)" }
                    val bodyText = obj.stringField("body_text").trim()
                    val bodyHtml = obj.stringField("body_html").trim()
                    val resolvedText = bodyText.ifBlank { EmailContentHelper.htmlToPlainText(bodyHtml) }.trim()
                    val createdAt = obj.stringField("created_at")
                    val parsedAttachments = parseTempMailIoAttachments(obj["attachments"] as? JsonArray)
                    val detail = MessageDetail(
                        id = id,
                        from = from,
                        to = listOf(EmailParticipant(name = "", address = account.address)),
                        cc = emptyList(),
                        subject = subject,
                        textBody = resolvedText.ifBlank { bodyHtml },
                        htmlBody = bodyHtml,
                        seen = false,
                        hasAttachments = parsedAttachments.isNotEmpty(),
                        attachments = parsedAttachments,
                        sizeBytes = (bodyText.length + bodyHtml.length).toLong(),
                        createdAt = createdAt,
                    )
                    cachedMessages["${account.address}:$id"] = detail
                    MessageSummary(
                        id = id,
                        from = from,
                        to = listOf(EmailParticipant(name = "", address = account.address)),
                        subject = subject,
                        intro = resolvedText.take(180),
                        seen = false,
                        hasAttachments = detail.hasAttachments,
                        sizeBytes = detail.sizeBytes,
                        createdAt = createdAt,
                    )
                }
            }
        }

    override suspend fun fetchMessageDetail(
        account: TempAccount,
        messageId: String,
    ): MessageDetail = withContext(Dispatchers.IO) {
        val url = "${BASE_URL}message/$messageId"
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    val obj = bodyString?.let { json.parseToJsonElement(it) as? JsonObject }
                    if (obj != null) {
                        val bodyText = obj.stringField("body_text").trim()
                        val bodyHtml = obj.stringField("body_html").trim()
                        val resolvedText = bodyText.ifBlank { EmailContentHelper.htmlToPlainText(bodyHtml) }.trim()
                        val parsedAttachments = parseTempMailIoAttachments(obj["attachments"] as? JsonArray)
                        return@withContext MessageDetail(
                            id = obj.stringField("id").ifBlank { messageId },
                            from = parseFromHeader(obj.stringField("from")),
                            to = listOf(EmailParticipant(name = "", address = account.address)),
                            cc = emptyList(),
                            subject = obj.stringField("subject").ifBlank { "(No subject)" },
                            textBody = resolvedText.ifBlank { bodyHtml },
                            htmlBody = bodyHtml,
                            seen = true,
                            hasAttachments = parsedAttachments.isNotEmpty(),
                            attachments = parsedAttachments,
                            sizeBytes = (bodyText.length + bodyHtml.length).toLong(),
                            createdAt = obj.stringField("created_at"),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to cached message from messages list
        }
        cachedMessages["${account.address}:$messageId"]
            ?: throw IOException("Message is no longer available or expired.")
    }

    override suspend fun deleteMessage(account: TempAccount, messageId: String): Unit =
        withContext(Dispatchers.IO) {
            cachedMessages.remove("${account.address}:$messageId")
            val request = Request.Builder()
                .url("${BASE_URL}message/$messageId")
                .delete()
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()
            runCatching {
                okHttpClient.newCall(request).execute().close()
            }
        }

    private fun parseTempMailIoAttachments(array: JsonArray?): List<MessageAttachment> {
        if (array == null) return emptyList()
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val attId = obj.stringField("id").ifBlank { return@mapNotNull null }
            val filename = obj.stringField("name").ifBlank { obj.stringField("filename") }
                .ifBlank { "attachment_$attId" }
            val rawUrl = obj.stringField("url").ifBlank { obj.stringField("download_url") }
            val downloadUrl = rawUrl.ifBlank { "${BASE_URL}attachment/$attId" }
            MessageAttachment(
                id = attId,
                filename = filename,
                contentType = obj.stringField("content_type").ifBlank { "application/octet-stream" },
                sizeBytes = obj.longField("size"),
                downloadUrl = downloadUrl,
            )
        }
    }

    companion object {
        const val BASE_URL = "https://api.internal.temp-mail.io/api/v3/"
        private const val USER_AGENT = "Mozilla/5.0"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val KNOWN_DOMAINS = listOf(
            "bwmyga.com",
            "ruutukf.com",
            "gmeenramy.com",
            "olipii.com",
            "ooynib.com",
            "tanpony.com",
            "ripelane.com",
        )
    }
}

class TempMailPlusClient(
    private val okHttpClient: OkHttpClient,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    },
) : FallbackMailClient {

    override val provider: MailProvider = MailProvider.TEMPMAIL_PLUS

    override fun supportedDomains(): List<MailDomain> = KNOWN_DOMAINS.map { domain ->
        MailDomain(
            id = "tempmailplus:$domain",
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
        val domainName = selectedDomain?.trim()?.takeIf { it.isNotBlank() } ?: KNOWN_DOMAINS.random()
        val address = "$localPart@$domainName"

        // Quick reachability check
        val pingUrl = BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("email", address)
            .addQueryParameter("limit", "1")
            .build()
        val request = Request.Builder()
            .url(pingUrl)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Connection hiccup—retrying automatically...")
            }
        }

        TempAccount(
            id = "tempmailplus:$address",
            address = address,
            password = "",
            token = address,
            createdAt = formatEpochSeconds(System.currentTimeMillis() / 1000L),
            provider = provider,
        )
    }

    override suspend fun fetchMessages(account: TempAccount): List<MessageSummary> =
        withContext(Dispatchers.IO) {
            val url = BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("email", account.address)
                .addQueryParameter("limit", "20")
                .build()
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Connection hiccup—retrying automatically...")
                }
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val root = try {
                    json.parseToJsonElement(bodyString).jsonObject
                } catch (_: Exception) {
                    return@withContext emptyList()
                }
                val list = root["mail_list"] as? JsonArray ?: return@withContext emptyList()
                list.mapNotNull { element ->
                    val obj = element as? JsonObject ?: return@mapNotNull null
                    val id = obj.stringField("mail_id")
                    if (id.isBlank()) return@mapNotNull null
                    val fromName = obj.stringField("from_name")
                    val fromMail = obj.stringField("from_mail").ifBlank { obj.stringField("from") }
                    val from = if (fromMail.contains("<")) {
                        parseFromHeader(fromMail)
                    } else {
                        EmailParticipant(name = fromName, address = fromMail)
                    }
                    val subject = obj.stringField("subject").ifBlank { "(No subject)" }
                    val isNew = obj.stringField("is_new")
                    val attCount = obj.longField("attachments_count")
                    MessageSummary(
                        id = id,
                        from = from,
                        to = listOf(EmailParticipant(name = "", address = account.address)),
                        subject = subject,
                        intro = "",
                        seen = isNew == "0" || isNew.equals("false", ignoreCase = true),
                        hasAttachments = attCount > 0,
                        sizeBytes = 0L,
                        createdAt = obj.stringField("time"),
                    )
                }
            }
        }

    override suspend fun fetchMessageDetail(
        account: TempAccount,
        messageId: String,
    ): MessageDetail = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/$messageId".toHttpUrl().newBuilder()
            .addQueryParameter("email", account.address)
            .build()
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Message is no longer available or expired.")
            }
            val bodyString = response.body?.string()
                ?: throw IOException("Message is no longer available or expired.")
            val obj = try {
                json.parseToJsonElement(bodyString).jsonObject
            } catch (_: Exception) {
                throw IOException("Message is no longer available or expired.")
            }
            val fromName = obj.stringField("from_name")
            val fromMail = obj.stringField("from_mail").ifBlank { obj.stringField("from") }
            val from = if (fromMail.contains("<")) {
                parseFromHeader(fromMail)
            } else {
                EmailParticipant(name = fromName, address = fromMail)
            }
            val rawText = obj.stringField("text").trim()
            val rawHtml = obj.stringField("html").trim()
            val resolvedText = rawText.ifBlank { EmailContentHelper.htmlToPlainText(rawHtml) }.trim()
            val parsedAttachments = (obj["attachments"] as? JsonArray)?.mapNotNull { el ->
                val att = el as? JsonObject ?: return@mapNotNull null
                val attId = att.stringField("attachment_id").ifBlank { att.stringField("id") }
                    .ifBlank { return@mapNotNull null }
                val filename = att.stringField("name").ifBlank { att.stringField("filename") }
                    .ifBlank { "attachment_$attId" }
                val downloadUrl = "$BASE_URL/$messageId/attachment/$attId".toHttpUrl().newBuilder()
                    .addQueryParameter("email", account.address)
                    .build()
                    .toString()
                MessageAttachment(
                    id = attId,
                    filename = filename,
                    contentType = att.stringField("content_type").ifBlank { "application/octet-stream" },
                    sizeBytes = att.longField("size"),
                    downloadUrl = downloadUrl,
                )
            } ?: emptyList()
            MessageDetail(
                id = obj.stringField("mail_id").ifBlank { messageId },
                from = from,
                to = listOf(EmailParticipant(name = "", address = account.address)),
                cc = emptyList(),
                subject = obj.stringField("subject").ifBlank { "(No subject)" },
                textBody = resolvedText.ifBlank { rawHtml },
                htmlBody = rawHtml,
                seen = true,
                hasAttachments = parsedAttachments.isNotEmpty(),
                attachments = parsedAttachments,
                sizeBytes = (rawText.length + rawHtml.length).toLong(),
                createdAt = obj.stringField("date").ifBlank { obj.stringField("time") },
            )
        }
    }

    override suspend fun deleteMessage(account: TempAccount, messageId: String): Unit =
        withContext(Dispatchers.IO) {
            val url = "$BASE_URL/$messageId".toHttpUrl().newBuilder()
                .addQueryParameter("email", account.address)
                .build()
            val request = Request.Builder()
                .url(url)
                .delete()
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()
            runCatching {
                okHttpClient.newCall(request).execute().close()
            }
        }

    companion object {
        const val BASE_URL = "https://tempmail.plus/api/mails"
        private const val USER_AGENT = "Mozilla/5.0"

        val KNOWN_DOMAINS = listOf(
            "mailto.plus",
            "fexpost.com",
            "fexbox.org",
            "mailbox.in.ua",
            "rover.info",
            "chitthi.in",
            "fextemp.com",
            "any.pink",
            "merepost.com",
        )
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
