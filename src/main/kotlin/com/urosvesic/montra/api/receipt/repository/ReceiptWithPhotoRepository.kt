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

    /** Receipts in the order of [ids]; ids of other users are dropped. */
    fun findByIds(
        userId: String,
        ids: List<UUID>,
    ): List<ReceiptWithPhoto> {
        if (ids.isEmpty()) return emptyList()
        val byId =
            jdbc
                .sql(
                    """
                    select $COLUMNS
                    from montra.receipts r
                    where r.user_id = :userId and r.id in (:ids)
                    """.trimIndent(),
                ).param("userId", userId)
                .param("ids", ids)
                .query { rs, _ -> mapRow(rs) }
                .list()
                .associateBy { it.receipt.id }
        return ids.mapNotNull { byId[it] }
    }

    /** Maps a row selected with [COLUMNS]; for other repositories that filter receipts their own way. */
    fun mapRow(rs: ResultSet): ReceiptWithPhoto = ReceiptWithPhoto(rowMapper.map(rs), rs.getBoolean("has_photo"))

    companion object {
        /** Select list for `montra.receipts r`, read by [mapRow]. */
        const val COLUMNS = """
            r.id, r.user_id, r.source, r.status, r.category, r.tax_id, r.business_name, r.location_name,
            r.address, r.city, r.pos_time, r.invoice_type, r.transaction_type, r.payments::text as payments,
            r.invoice_number, r.total_amount, r.sdc_time, r.journal, r.verification_url, r.created_at,
            exists(select 1 from montra.receipt_attachments a where a.receipt_id = r.id and a.status <> 'PENDING') as has_photo
        """
    }
}
