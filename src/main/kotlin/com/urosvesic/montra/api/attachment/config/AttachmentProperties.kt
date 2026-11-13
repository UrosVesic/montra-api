package com.urosvesic.montra.api.attachment.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** Attachments live in the receipts bucket under attachments/ (S3 events for it go to the receipt processor, which marks photos ATTACHED). */
@ConfigurationProperties("montra.attachments")
data class AttachmentProperties(
    val bucket: String,
    val urlTtl: Duration = Duration.ofMinutes(5),
    val maxSizeBytes: Long = 10L * 1024 * 1024,
)
