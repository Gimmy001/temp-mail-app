package com.tempmail.app

import com.tempmail.app.util.EmailContentHelper
import com.tempmail.app.util.FormatUtils
import com.tempmail.app.util.OtpExtractor
import com.tempmail.app.util.RandomCredentialsGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilTests {

    @Test
    fun randomLocalPartAndPasswordAreValid() {
        val local = RandomCredentialsGenerator.generateLocalPart()
        assertTrue(local.matches(Regex("^[a-z]+\\.[a-z]{2}\\d{4}$")))

        val password = RandomCredentialsGenerator.generatePassword(20)
        assertEquals(20, password.length)

        val sanitized = RandomCredentialsGenerator.sanitizeLocalPart("  Hello@World!_2026. ")
        assertEquals("helloworld_2026", sanitized)
    }

    @Test
    fun formatUtilsFormatsSizesInitialsAndRelativeTimes() {
        assertEquals("512 B", FormatUtils.formatFileSize(512))
        assertEquals("2.0 KB", FormatUtils.formatFileSize(2048))
        assertEquals("1.5 MB", FormatUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))

        assertEquals("JD", FormatUtils.senderInitials("Jane Doe", "j@example.com"))
        assertEquals("NO", FormatUtils.senderInitials("", "noreply@example.com"))

        val baseMillis = FormatUtils.parseIsoTimestampMillis("2026-12-25T12:00:00+00:00")
        assertNotNull(baseMillis)
        assertEquals("Just now", FormatUtils.formatRelativeTime("2026-12-25T11:59:30+00:00", baseMillis!!))
        assertEquals("5m ago", FormatUtils.formatRelativeTime("2026-12-25T11:55:00Z", baseMillis))
        assertEquals("3h ago", FormatUtils.formatRelativeTime("2026-12-25T09:00:00.000+00:00", baseMillis))
        assertEquals("Yesterday", FormatUtils.formatRelativeTime("2026-12-24T10:00:00+00:00", baseMillis))
    }

    @Test
    fun emailContentHelperStripsScriptsAndEventHandlers() {
        val raw = """<div onclick="alert(1)"><p>Welcome!</p><script>evil()</script></div>"""
        val wrapped = EmailContentHelper.wrapHtmlForViewer(raw, isDarkTheme = true)

        assertFalse(wrapped.contains("<script", ignoreCase = true))
        assertFalse(wrapped.contains("onclick=", ignoreCase = true))
        assertTrue(wrapped.contains("Welcome!"))
        assertTrue(wrapped.contains("#14181F"))

        val plain = EmailContentHelper.htmlToPlainText("<p>Code:&nbsp;<b>1234</b></p><br/><p>Thanks &amp; bye</p>")
        assertEquals("Code: 1234\n\nThanks & bye", plain)
    }

    @Test
    fun otpExtractorDetectsCodesAndFormatsCountdown() {
        assertEquals("482910", OtpExtractor.extractOtp("Your verification code is 482910"))
        assertEquals("7391", OtpExtractor.extractOtp("Use OTP: 7391 to sign in"))
        assertEquals("12345678", OtpExtractor.extractOtp("Security token 12345678"))
        assertNull(OtpExtractor.extractOtp("Welcome to Ghost Mail 2026"))
        assertEquals("10:00", OtpExtractor.formatCountdown(600))
        assertEquals("00:45", OtpExtractor.formatCountdown(45))
        assertEquals("00:00", OtpExtractor.formatCountdown(-5))
    }
}
