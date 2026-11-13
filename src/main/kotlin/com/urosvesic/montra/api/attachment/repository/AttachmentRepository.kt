package com.urosvesic.montra.api.attachment.repository

import com.urosvesic.montra.api.attachment.model.StoredAttachment
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.util.UUID

/**
 * montra.receipt_attachments holds every receipt file: SCAN rows written by the receipt processor
 * (the image the receipt was read from) and PHOTO rows written here (photos attached later).
 */
@Repository
class AttachmentRepository(
    private val jdbc: JdbcClient,
) {
    /** Records a confirmed photo. Confirming the same key twice is a no-op. */
    fun insertPhotoIfAbsent(
        receiptId: UUID,
        userId: String,
        bucket: String,
        s3Key: String,
        contentType: String?,
        sizeBytes: Long,
    ) {
        jdbc
            .sql(
                """
                insert into montra.receipt_attachments (receipt_id, user_id, bucket, s3_key, content_type, size_bytes, kind, status)
                values (:receiptId, :userId, :bucket, :s3Key, :contentType, :sizeBytes, 'PHOTO', 'ATTACHED')
                on conflict (s3_key) do nothing
                """.trimIndent(),
            ).param("receiptId", receiptId)
            .param("userId", userId)
            .param("bucket", bucket)
            .param("s3Key", s3Key)
            .param("contentType", contentType)
            .param("sizeBytes", sizeBytes)
            .update()
    }

    /** The receipt's newest file of either kind (a later photo wins over the original scan). */
    fun findLatest(
        userId: String,
        receiptId: UUID,
    ): StoredAttachment? =
        jdbc
            .sql(
                """
                select bucket, s3_key, content_type from montra.receipt_attachments
                where receipt_id = :receiptId and user_id = :userId
                order by created_at desc
                limit 1
                """.trimIndent(),
            ).param("receiptId", receiptId)
            .param("userId", userId)
            .query { rs, _ -> StoredAttachment(rs.getString("bucket"), rs.getString("s3_key"), rs.getString("content_type")) }
            .optional()
            .orElse(null)
}
