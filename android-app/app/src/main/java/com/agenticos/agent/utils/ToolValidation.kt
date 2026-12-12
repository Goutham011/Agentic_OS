package com.agenticos.agent.utils

import java.net.InetAddress

/**
 * Input-validation helpers shared by tool implementations and unit tests.
 *
 * Keeping the sanitization/validation logic here (instead of duplicating it
 * in each tool or test) ensures tests exercise the same code the app runs.
 */
object ToolValidation {
    /**
     * Sanitize a phone number: keep ASCII digits plus '+', '(', ')', '-'.
     * Unicode digits (Arabic-Indic, Bengali, etc.) are stripped, preventing
     * validation bypass via look-alike characters.
     */
    fun sanitizePhone(raw: String): String = raw.replace(Regex("[^0-9+()-]"), "")

    /** A valid phone number is 6-20 characters after sanitization. */
    fun isValidPhone(sanitized: String): Boolean = sanitized.length in 6..20 && Regex("^[0-9+()\\-]+$").matches(sanitized)

    /**
     * Coerce an SMS list limit to the supported range. Missing/invalid values
     * default to 10; out-of-range values are clamped.
     */
    fun coerceSmsLimit(raw: String?): Int = (raw?.toIntOrNull() ?: 10).coerceIn(1, 100)
}

/**
 * SSRF guard for URL-fetching tools.
 *
 * Blocks requests aimed at loopback, private, link-local, or the cloud
 * instance-metadata endpoint. Pure logic (DNS + range checks) so it is
 * unit-testable on the JVM.
 */
object UrlSecurityGuard {
    fun isInternalHost(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true) ||
            host == "127.0.0.1" ||
            host == "::1" ||
            host == "0.0.0.0" ||
            host.equals("metadata.google.internal", ignoreCase = true) ||
            host == "169.254.169.254"
        ) {
            return true
        }

        try {
            val addresses = InetAddress.getAllByName(host)
            for (addr in addresses) {
                if (addr.isLoopbackAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isMulticastAddress
                ) {
                    return true
                }

                val ipBytes = addr.address
                if (ipBytes.size == 4) {
                    val first = ipBytes[0].toInt() and 0xFF
                    val second = ipBytes[1].toInt() and 0xFF
                    // 10.0.0.0/8
                    if (first == 10) return true
                    // 172.16.0.0/12
                    if (first == 172 && second in 16..31) return true
                    // 192.168.0.0/16
                    if (first == 192 && second == 168) return true
                    // 169.254.0.0/16
                    if (first == 169 && second == 254) return true
                }
            }
        } catch (e: Exception) {
            // If DNS resolution fails, block for safety.
            return true
        }

        return false
    }

    /**
     * True when [url] should not be fetched by a web tool: non-http(s)
     * scheme, missing host, or internal host.
     */
    fun isBlockedUrl(url: String): Boolean {
        val uri =
            try {
                java.net.URI(url)
            } catch (e: Exception) {
                return true
            }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return true
        val host = uri.host ?: return true
        return isInternalHost(host.lowercase())
    }
}
