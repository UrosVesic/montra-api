package com.urosvesic.montra.api.suf.client.model

import java.net.URI

/**
 * A verification link that is safe for the server to fetch: https, exactly [HOST], default
 * port (absent or explicit 443, real fiscal QRs contain `:443`), no user info, path under `/v/`. The constructor is private, so [SufClient] can only be
 * called with a URL that went through [of] (no SSRF to other hosts/ports).
 */
@JvmInline
value class SufVerificationUrl private constructor(
    val uri: URI,
) {
    companion object {
        const val HOST = "suf.purs.gov.rs"

        fun of(url: String): SufVerificationUrl {
            val uri = runCatching { URI(url.trim()) }.getOrNull()
            require(
                uri != null &&
                    uri.scheme == "https" &&
                    uri.host == HOST &&
                    (uri.port == -1 || uri.port == 443) &&
                    uri.rawUserInfo == null &&
                    uri.rawPath?.startsWith("/v/") == true,
            ) { "verificationUrl must be an https://$HOST/v/ link" }
            return SufVerificationUrl(uri)
        }
    }
}
