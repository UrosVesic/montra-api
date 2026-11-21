package com.urosvesic.montra.api.expense.repository

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

/**
 * A receipt belongs to the period of its wall-clock purchase time (purchase_local), so it keeps
 * its month wherever it is viewed from. Refunds count negative.
 * The period filter uses the index receipts_user_purchase_local_idx (migration V9).
 */
@Repository
class ExpenseRepository(
    private val jdbc: JdbcClient,
) {
    /** The user's receipts in the period, newest first, at most [limit] rows. */
    fun findInPeriod(
        userId: String,
        period: Period,
        limit: Int,
    ): List<ExpenseRow> =
        jdbc
            .sql(
                """
                select r.id,
                       coalesce(r.pos_time, r.created_at) as purchased_at,
                       r.purchase_local,
                       r.business_name,
                       r.category,
                       r.status,
                       case when r.transaction_type = 'REFUND' then -r.total_amount else r.total_amount end as amount,
                       r.currency,
                       exists(select 1 from montra.receipt_attachments a
                              where a.receipt_id = r.id and a.status <> 'PENDING') as has_photo
                from montra.receipts r
                where r.user_id = :userId
                  and r.purchase_local >= :from
                  and r.purchase_local < :to
                order by r.purchase_local desc
                limit :limit
                """.trimIndent(),
            ).param("userId", userId)
            .param("from", period.from)
            .param("to", period.to)
            .param("limit", limit)
            .query { rs, _ ->
                ExpenseRow(
                    id = rs.getObject("id", UUID::class.java),
                    purchasedAt = rs.getObject("purchased_at", OffsetDateTime::class.java),
                    purchasedLocal = rs.getObject("purchase_local", LocalDateTime::class.java),
                    merchant = rs.getString("business_name"),
                    // lenient: an unknown/retired category reads as uncategorized
                    category = rs.getString("category")?.let { name -> ReceiptCategory.entries.firstOrNull { it.name == name } },
                    amount = rs.getBigDecimal("amount"),
                    currency = rs.getString("currency"),
                    status = ReceiptStatus.valueOf(rs.getString("status")),
                    hasPhoto = rs.getBoolean("has_photo"),
                )
            }.list()
}
