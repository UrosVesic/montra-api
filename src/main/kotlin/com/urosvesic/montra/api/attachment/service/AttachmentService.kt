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
 * Photo attachment for a saved receipt: a presigned PUT plus a PENDING row. The S3 event handled by
 * the receipt processor marks it ATTACHED. The key is generated here and encodes user + receipt,
 * so a client can only attach to its own receipts.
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
        attachments.insertPendingPhoto(receiptId, userId, properties.bucket, key, contentType.lowercase())
        val url = s3.presignPut(key, contentType.lowercase())
        return AttachmentUploadResponse(url.toString(), expiry())
    }

    /** Presigned URL of the receipt's newest file: an attached photo, else the original scan. */
    fun photo(receiptId: UUID): PhotoResponse {
        val file =
            attachments.findLatest(currentUserId(), receiptId) ?: throw NotFoundException("This receipt has no photo.", "PHOTO_NOT_FOUND")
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
