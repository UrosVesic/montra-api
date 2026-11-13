package com.urosvesic.montra.api.attachment.dto

import jakarta.validation.constraints.NotBlank
import java.time.Instant

data class CreateAttachmentRequest(
    @field:NotBlank val contentType: String,
)

/** PUT the file to uploadUrl with the same Content-Type, then confirm with key. */
data class AttachmentUploadResponse(
    val uploadUrl: String,
    val key: String,
    val expiresAt: Instant,
)

data class ConfirmAttachmentRequest(
    @field:NotBlank val key: String,
)

/** contentType may be null for scans (S3 events don't carry it); treat as an image. */
data class PhotoResponse(
    val url: String,
    val contentType: String?,
    val expiresAt: Instant,
)
