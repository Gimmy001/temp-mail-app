package com.tempmail.app.util

import java.security.SecureRandom

object RandomCredentialsGenerator {

    private val WORD_PARTS = listOf(
        "amber", "azure", "breeze", "cedar", "cloud", "cobalt", "coral", "crisp",
        "delta", "drift", "ember", "fern", "flint", "frost", "grove", "harbor",
        "ivory", "jade", "linden", "maple", "meadow", "mist", "nova", "oasis",
        "onyx", "orbit", "pine", "prism", "quartz", "ridge", "river", "sage",
        "silver", "slate", "solar", "spark", "spruce", "stone", "swift", "terra",
        "timber", "vale", "vapor", "vivid", "willow", "zenith",
    )

    private const val PASSWORD_CHARS =
        "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#\$%*"

    private val random = SecureRandom()

    fun generateLocalPart(): String {
        val word = WORD_PARTS[random.nextInt(WORD_PARTS.size)]
        val suffix = 1000 + random.nextInt(9000)
        val tag = ('a' + random.nextInt(26)).toString() + ('a' + random.nextInt(26)).toString()
        return "$word.$tag$suffix"
    }

    fun generatePassword(length: Int = 20): String {
        val safeLength = length.coerceAtLeast(12)
        return buildString(safeLength) {
            repeat(safeLength) {
                append(PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)])
            }
        }
    }

    fun sanitizeLocalPart(input: String): String {
        return input
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9._-]"), "")
            .trim('.', '-', '_')
    }
}
