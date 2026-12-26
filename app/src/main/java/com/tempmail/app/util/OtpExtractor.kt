package com.tempmail.app.util

import java.util.Locale

object OtpExtractor {

    private val KEYWORD_OTP_REGEX = Regex(
        pattern = """(?:otp|code|verification|verify|pin|passcode|token|one[- ]time|security|login|confirm)[^0-9\n]{0,28}\b(\d{4,8})\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val REVERSE_KEYWORD_OTP_REGEX = Regex(
        pattern = """\b(\d{4,8})\b[^0-9\n]{0,24}(?:is your|otp|verification|code|pin|passcode)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val GENERIC_OTP_REGEX = Regex("""(?<!\d)(\d{4,8})(?!\d)""")

    fun extractOtp(vararg sources: String?): String? {
        val combined = sources.filterNotNull().joinToString(separator = "\n").trim()
        if (combined.isEmpty()) return null

        KEYWORD_OTP_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }
        REVERSE_KEYWORD_OTP_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }

        val candidates = GENERIC_OTP_REGEX.findAll(combined)
            .map { it.groupValues[1] }
            .filterNot { isLikelyYear(it) }
            .toList()

        return candidates.firstOrNull { it.length == 6 }
            ?: candidates.firstOrNull { it.length in 4..8 }
    }

    private fun isLikelyYear(digits: String): Boolean {
        if (digits.length != 4) return false
        val value = digits.toIntOrNull() ?: return false
        return value in 1990..2035
    }

    private val URL_REGEX = Regex(
        pattern = """https?://[^\s<>"')\]]+""",
        option = RegexOption.IGNORE_CASE,
    )

    private val VERIFY_URL_KEYWORDS = listOf(
        "verify",
        "confirm",
        "activate",
        "validation",
        "validate",
        "magic",
        "auth",
        "token=",
        "code=",
        "login",
        "signin",
        "signup",
        "email-verification",
        "reset",
    )

    fun extractUrls(source: String?): List<String> {
        if (source.isNullOrBlank()) return emptyList()
        return URL_REGEX.findAll(source)
            .map { it.value.trimEnd('.', ',', ';', ':', '!', '?') }
            .distinct()
            .toList()
    }

    fun extractVerificationLink(vararg sources: String?): String? {
        val urls = sources.flatMap { extractUrls(it) }.distinct()
        if (urls.isEmpty()) return null
        return urls.firstOrNull { url ->
            val lower = url.lowercase(Locale.US)
            VERIFY_URL_KEYWORDS.any { kw -> lower.contains(kw) }
        } ?: urls.firstOrNull()
    }

    fun formatCountdown(remainingSeconds: Long): String {
        val clamped = remainingSeconds.coerceAtLeast(0L)
        val minutes = clamped / 60L
        val seconds = clamped % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

