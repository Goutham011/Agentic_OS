package com.agenticos.agent.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.utils.ModelDownloader
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLPeerUnverifiedException

/**
 * SEC-4: TLS certificate pinning tests.
 *
 * Two pinning mechanisms are verified:
 *  - huggingface.co: OkHttp CertificatePinner (ModelDownloader) — a MITM
 *    cert with a different key is rejected even if the device trusts the
 *    attacker's CA (pins are key hashes, not trust decisions).
 *  - duckduckgo.com: res/xml/network_security_config.xml pin-set, enforced
 *    on java.net connections that Jsoup (web search / summarize tools) uses.
 *
 * These tests require network access on the device (CI device farm is
 * network-enabled). Pin values are rotation-tolerant: leaf + intermediate +
 * root per domain, so a routine leaf rotation cannot break the app.
 */
@RunWith(AndroidJUnit4::class)
class NetworkSecurityInstrumentedTest {
    private fun pinnedHfClient(timeoutSeconds: Long = 30) =
        OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .certificatePinner(ModelDownloader.certificatePinner)
            .build()

    @Test
    fun pinnedClientCompletesHandshakeWithHuggingFace() {
        val client = pinnedHfClient()
        val response = client.newCall(Request.Builder().url("https://huggingface.co/").build()).execute()
        // TLS handshake + pin verification succeeded; the HTTP code just
        // proves a real response was received (follows redirects by default).
        assertTrue(
            "Expected a real response from huggingface.co, got ${response.code}",
            response.code in 200..499,
        )
        response.close()
    }

    @Test
    fun wrongPinsRejectCertificate() {
        // A MITM CA is fully trusted by the platform trust store, but its
        // key hash does not match our pins — the handshake must fail.
        val badPinner =
            CertificatePinner.Builder()
                .add("huggingface.co", "sha256/QWxUX3Bpbl9mYWlsX3Rlc3Rfa2V5X2Zvcl9waW5faGFzaF9jaGVjaz==")
                .build()
        val client =
            OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .certificatePinner(badPinner)
                .build()
        val request = Request.Builder().url("https://huggingface.co/").build()
        assertThrows(
            "Pinning must reject a certificate whose key hash does not match",
            SSLPeerUnverifiedException::class.java,
        ) {
            client.newCall(request).execute()
        }
    }

    @Test
    fun jsoupReachesDuckDuckGoThroughPinnedJavaNet() {
        // Jsoup uses HttpURLConnection, which honors the XML pin-set. A
        // successful fetch proves the duckduckgo.com pins are current.
        val doc = Jsoup.connect("https://duckduckgo.com/html/?q=android").timeout(20_000).get()
        assertNotNull(doc.body())
    }
}
