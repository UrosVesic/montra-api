package com.urosvesic.montra.api.attachment.config

import java.time.Duration
import org.springframework.boot.context.properties.ConfigurationProperties

/** Attachments live in the receipts bucket under attachments/ (no S3 event for that prefix). */
@ConfigurationProperties("montra.attachments")
data class AttachmentProperties(
    val bucket: String,
    val urlTtl: Duration = Duration.ofMinutes(5),
    val maxSizeBytes: Long = 10L * 1024 * 1024,
)
