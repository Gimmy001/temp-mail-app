package com.tempmail.app.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object FormatUtils {

    private val ISO_PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    fun parseIsoTimestampMillis(isoString: String): Long? {
        if (isoString.isBlank()) return null
        // Normalize "+00:00" or fractional digits longer than milliseconds
        val normalized = isoString.trim()
            .replace(Regex("\\.(\\d{3})\\d+"), ".$1")
        for (pattern in ISO_PATTERNS) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                val parsed = parser.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: ParseException) {
                // Try next format
            } catch (_: IllegalArgumentException) {
                // XXX pattern compatibility fallback
            }
        }
        // Fallback for API 24-compatible timezone offset stripping "+00:00" -> "+0000"
        val compactOffset = normalized.replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        for (pattern in listOf("yyyy-MM-dd'T'HH:mm:ss.SSSZ", "yyyy-MM-dd'T'HH:mm:ssZ")) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                val parsed = parser.parse(compactOffset)
                if (parsed != null) return parsed.time
            } catch (_: ParseException) {
                // Ignore
            }
        }
        return null
    }

    fun formatRelativeTime(isoString: String, nowMillis: Long = System.currentTimeMillis()): String {
        val timestamp = parseIsoTimestampMillis(isoString) ?: return ""
        val diffSeconds = ((nowMillis - timestamp) / 1000L)
        if (diffSeconds < 0 && abs(diffSeconds) < 60) return "Just now"
        if (diffSeconds in 0..59) return "Just now"
        val diffMinutes = diffSeconds / 60
        if (diffMinutes in 1..59) return "${diffMinutes}m ago"
        val diffHours = diffMinutes / 60
        if (diffHours in 1..23) return "${diffHours}h ago"
        val diffDays = diffHours / 24
        if (diffDays == 1L) return "Yesterday"
        if (diffDays in 2..6) return "${diffDays}d ago"

        val formatter = SimpleDateFormat("MMM d", Locale.getDefault())
        return formatter.format(Date(timestamp))
    }

    fun formatFullDateTime(isoString: String): String {
        val timestamp = parseIsoTimestampMillis(isoString) ?: return isoString
        val formatter = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
        return formatter.format(Date(timestamp))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 0) return "0 B"
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.1f GB", gb)
    }

    fun formatLastUpdated(epochMillis: Long): String {
        val formatter = SimpleDateFormat("h:mm:ss a", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun senderInitials(name: String, address: String): String {
        val source = name.trim().ifEmpty { address.substringBefore("@").trim() }
        if (source.isEmpty()) return "?"
        val parts = source.split(Regex("[\\s._-]+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
            source.length >= 2 -> source.take(2).uppercase(Locale.US)
            else -> source.take(1).uppercase(Locale.US)
        }
    }
}
