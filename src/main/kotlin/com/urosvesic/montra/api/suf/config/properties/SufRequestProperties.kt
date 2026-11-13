package com.urosvesic.montra.api.suf.config.properties

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** Keep connect + read (plus Jev and DB) under the ~30s API Gateway integration timeout. */
@ConfigurationProperties(prefix = "suf.request")
data class SufRequestProperties(
    val connectTimeout: Duration = Duration.ofSeconds(3),
    val readTimeout: Duration = Duration.ofSeconds(8),
)
