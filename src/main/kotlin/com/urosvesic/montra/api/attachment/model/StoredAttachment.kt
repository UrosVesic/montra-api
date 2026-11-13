package com.urosvesic.montra.api.attachment.model

/** A receipt file: an original scan (receipt processor) or an attached photo (this API). */
data class StoredAttachment(
    val bucket: String,
    val s3Key: String,
    val contentType: String?,
)
