package com.agenticos.agent.tools

import com.agenticos.agent.utils.UrlSecurityGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Security tests for SummarizeUrlTool SSRF protection.
 *
 * Uses the shared [UrlSecurityGuard] utility to ensure tests exercise
 * the same code that runs in production tools.
 */
class SummarizeUrlToolTest {
    @Test
    fun testLocalhostIsInternal() {
        assertTrue("localhost should be blocked", UrlSecurityGuard.isInternalHost("localhost"))
    }

    @Test
    fun testLoopbackIpv4IsInternal() {
        assertTrue("127.0.0.1 should be blocked", UrlSecurityGuard.isInternalHost("127.0.0.1"))
    }

    @Test
    fun testLoopbackIpv6IsInternal() {
        assertTrue("::1 should be blocked", UrlSecurityGuard.isInternalHost("::1"))
    }

    @Test
    fun testZeroIpIsInternal() {
        assertTrue("0.0.0.0 should be blocked", UrlSecurityGuard.isInternalHost("0.0.0.0"))
    }

    @Test
    fun testMetadataEndpointIsInternal() {
        assertTrue(
            "metadata.google.internal should be blocked",
            UrlSecurityGuard.isInternalHost("metadata.google.internal"),
        )
    }

    @Test
    fun testCloudInstanceMetadataIsInternal() {
        assertTrue(
            "169.254.169.254 should be blocked",
            UrlSecurityGuard.isInternalHost("169.254.169.254"),
        )
    }

    @Test
    fun testPrivateNetwork10IsInternal() {
        assertTrue("10.0.0.1 should be blocked", UrlSecurityGuard.isInternalHost("10.0.0.1"))
        assertTrue("10.255.255.255 should be blocked", UrlSecurityGuard.isInternalHost("10.255.255.255"))
    }

    @Test
    fun testPrivateNetwork172IsInternal() {
        assertTrue("172.16.0.1 should be blocked", UrlSecurityGuard.isInternalHost("172.16.0.1"))
        assertTrue("172.31.255.255 should be blocked", UrlSecurityGuard.isInternalHost("172.31.255.255"))
        assertTrue("172.15.0.1 should NOT be blocked (outside 172.16/12)", !UrlSecurityGuard.isInternalHost("172.15.0.1"))
    }

    @Test
    fun testPrivateNetwork192168IsInternal() {
        assertTrue("192.168.0.1 should be blocked", UrlSecurityGuard.isInternalHost("192.168.0.1"))
        assertTrue("192.168.255.255 should be blocked", UrlSecurityGuard.isInternalHost("192.168.255.255"))
    }

    @Test
    fun testPublicHostIsNotInternal() {
        assertFalse("Google DNS should NOT be blocked", UrlSecurityGuard.isInternalHost("8.8.8.8"))
        assertFalse("Cloudflare DNS should NOT be blocked", UrlSecurityGuard.isInternalHost("1.1.1.1"))
    }

    @Test
    fun testDnsResolutionFailureIsBlocked() {
        // Invalid/non-existent host should be blocked (fail-safe)
        assertTrue(
            "Invalid host should be blocked",
            UrlSecurityGuard.isInternalHost("this-host-definitely-does-not-exist-12345.invalid"),
        )
    }

    @Test
    fun testBlockedUrlRejectsHttp() {
        assertFalse(
            "http://localhost blocked by isBlockedUrl",
            !UrlSecurityGuard.isBlockedUrl("http://localhost/"),
        )
    }

    @Test
    fun testBlockedUrlRejectsFtp() {
        assertTrue("ftp://anywhere is blocked", UrlSecurityGuard.isBlockedUrl("ftp://example.com"))
    }

    @Test
    fun testBlockedUrlAcceptsHttpsPublic() {
        assertFalse(
            "https://example.com should NOT be blocked",
            UrlSecurityGuard.isBlockedUrl("https://example.com"),
        )
    }

    @Test
    fun testBlockedUrlRejectsMetadataEndpoint() {
        assertTrue(
            "metadata endpoint should be blocked",
            UrlSecurityGuard.isBlockedUrl("http://169.254.169.254/latest/meta-data/"),
        )
    }
}
