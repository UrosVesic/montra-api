package com.urosvesic.montra.api.receipt.repository

import com.urosvesic.montra.api.receipt.repository.model.ReceiptWithPhoto
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID

/** Receipts joined with whether a photo exists, as [ReceiptWithPhoto]. Scoped to the user. */
@Repository
class ReceiptWithPhotoRepository(
    private val jdbc: JdbcClient,
    private val rowMapper: ReceiptRowMapper,
) {
    fun findById(
        userId: String,
        id: UUID,
    ): ReceiptWithPhoto? =
        jdbc
            .sql(
                """
                select $COLUMNS
                from montra.receipts r
                where r.user_id = :userId and r.id = :id
                """.trimIndent(),
            ).param("userId", userId)
            .param("id", id)
            .query { rs, _ -> mapRow(rs) }
            .optional()
            .orElse(null)

    /** Same photo rule as [COLUMNS]; callers check receipt ownership first. */
    fun hasPhoto(receiptId: UUID): Boolean =
        jdbc
            .sql("select $HAS_PHOTO from montra.receipts r where r.id = :id")
            .param("id", receiptId)
            .query(Boolean::class.java)
            .single()

    /** Maps a row selected with [COLUMNS]; for other repositories that filter receipts their own way. */
    fun mapRow(rs: ResultSet): ReceiptWithPhoto = ReceiptWithPhoto(rowMapper.map(rs), rs.getBoolean("has_photo"))

    companion object {
        /** Whether `montra.receipts r` has a non-pending attachment. */
        const val HAS_PHOTO =
            "exists(select 1 from montra.receipt_attachments a where a.receipt_id = r.id and a.status <> 'PENDING') as has_photo"

        /** Select list for `montra.receipts r`, read by [mapRow]. */
        const val COLUMNS = """
            r.id, r.user_id, r.source, r.status, r.category, r.tax_id, r.business_name, r.location_name,
            r.address, r.city, r.pos_time, r.purchase_local, r.invoice_type, r.transaction_type, r.payments::text as payments,
            r.invoice_number, r.total_amount, r.currency, r.sdc_time, r.journal, r.verification_url, r.created_at,
            $HAS_PHOTO
        """
    }
}
