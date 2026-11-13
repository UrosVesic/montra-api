package com.urosvesic.montra.api.attachment.service

import com.urosvesic.montra.api.attachment.client.S3AttachmentClient
import com.urosvesic.montra.api.attachment.config.AttachmentProperties
import com.urosvesic.montra.api.attachment.dto.AttachmentUploadResponse
import com.urosvesic.montra.api.attachment.dto.PhotoResponse
import com.urosvesic.montra.api.attachment.repository.AttachmentRepository
import com.urosvesic.montra.api.receipt.service.ReceiptService
import com.urosvesic.montra.api.security.currentUserId
import com.urosvesic.montra.api.web.NotFoundException
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

/**
 * Two-step photo attachment for a saved receipt: presigned PUT, then confirm. The key is
 * generated here and encodes user + receipt, so a client can only attach to its own receipts.
 */
@Service
class AttachmentService(
    private val receipts: ReceiptService,
    private val attachments: AttachmentRepository,
    private val s3: S3AttachmentClient,
    private val properties: AttachmentProperties,
) {
    fun createUpload(
        receiptId: UUID,
        contentType: String,
    ): AttachmentUploadResponse {
        val extension =
            requireNotNull(EXTENSIONS[contentType.lowercase()]) {
                "contentType must be one of ${EXTENSIONS.keys}"
            }
        val userId = currentUserId()
        receipts.requireOwned(receiptId)
        val key = "${prefix(userId, receiptId)}${UUID.randomUUID()}.$extension"
        val url = s3.presignPut(key, contentType.lowercase())
        return AttachmentUploadResponse(url.toString(), key, expiry())
    }

    fun confirm(
        receiptId: UUID,
        key: String,
    ) {
        val userId = currentUserId()
        receipts.requireOwned(receiptId)
        require(key.startsWith(prefix(userId, receiptId)) && !key.contains("..")) { "Key does not belong to this receipt" }
        val head = s3.head(key) ?: throw NotFoundException("Attachment was not uploaded")
        require(head.contentLength() <= properties.maxSizeBytes) {
            "Attachment is larger than ${properties.maxSizeBytes / (1024 * 1024)} MB"
        }
        attachments.insertPhotoIfAbsent(receiptId, userId, properties.bucket, key, head.contentType(), head.contentLength())
    }

    /** Presigned URL of the receipt's newest file: an attached photo, else the original scan. */
    fun photo(receiptId: UUID): PhotoResponse {
        val file = attachments.findLatest(currentUserId(), receiptId) ?: throw NotFoundException("No photo")
        return PhotoResponse(s3.presignGet(file.bucket, file.s3Key).toString(), file.contentType, expiry())
    }

    private fun prefix(
        userId: String,
        receiptId: UUID,
    ) = "attachments/$userId/$receiptId/"

    private fun expiry(): Instant = Instant.now().plus(properties.urlTtl)

    private companion object {
        val EXTENSIONS = mapOf("image/jpeg" to "jpg", "image/png" to "png", "application/pdf" to "pdf")
    }
}
