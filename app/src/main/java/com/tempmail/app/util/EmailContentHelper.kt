package com.tempmail.app.util

object EmailContentHelper {

    private val SCRIPT_TAG_REGEX = Regex(
        pattern = "<script\\b[^>]*>[\\s\\S]*?</script>",
        option = RegexOption.IGNORE_CASE,
    )

    private val EVENT_HANDLER_REGEX = Regex(
        pattern = "\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)",
        option = RegexOption.IGNORE_CASE,
    )

    /**
     * Wraps raw email HTML in a safe, responsive document with dark-mode aware styling
     * and strips inline script tags/event handlers as defense in depth alongside disabling
     * JavaScript on the WebView.
     */
    fun wrapHtmlForViewer(rawHtml: String, isDarkTheme: Boolean): String {
        val sanitized = rawHtml
            .replace(SCRIPT_TAG_REGEX, "")
            .replace(EVENT_HANDLER_REGEX, "")

        val bgHex = if (isDarkTheme) "#14181F" else "#FFFFFF"
        val textHex = if (isDarkTheme) "#E2E8F0" else "#1E293B"
        val linkHex = if (isDarkTheme) "#5EEAD4" else "#0F766E"
        val borderHex = if (isDarkTheme) "#334155" else "#CBD5E1"
        val colorScheme = if (isDarkTheme) "dark" else "light"

        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="utf-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=3.0" />
                <meta name="color-scheme" content="$colorScheme" />
                <style>
                    html, body {
                        margin: 0;
                        padding: 12px 14px;
                        background-color: $bgHex;
                        color: $textHex;
                        font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                        font-size: 15px;
                        line-height: 1.55;
                        word-wrap: break-word;
                        overflow-wrap: break-word;
                    }
                    img, video, iframe {
                        max-width: 100% !important;
                        height: auto !important;
                    }
                    table {
                        max-width: 100% !important;
                        border-collapse: collapse;
                    }
                    pre, code {
                        white-space: pre-wrap;
                        word-break: break-word;
                        font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
                        font-size: 13px;
                    }
                    blockquote {
                        margin: 8px 0;
                        padding-left: 12px;
                        border-left: 3px solid $borderHex;
                        opacity: 0.85;
                    }
                    a {
                        color: $linkHex;
                        word-break: break-all;
                    }
                </style>
            </head>
            <body>
                $sanitized
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Converts basic HTML to readable plain text when the API returns only HTML without a text body.
     */
    fun htmlToPlainText(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        return rawHtml
            .replace(SCRIPT_TAG_REGEX, "")
            .replace(Regex("<style\\b[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|li|tr|h[1-6])>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
