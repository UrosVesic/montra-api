package com.urosvesic.montra.api.expense.repository

import com.urosvesic.montra.api.expense.model.ExpenseGroupTotal
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.receipt.repository.ReceiptRepository
import com.urosvesic.montra.api.receipt.repository.model.ReceiptWithPhoto
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

/**
 * A receipt belongs to the period of its purchase time (pos_time), or of its upload time when
 * the purchase time is unknown. Refunds count negative.
 */
@Repository
class ExpenseRepository(
    private val jdbc: JdbcClient,
    private val receipts: ReceiptRepository,
) {
    fun totalsByGroup(
        userId: String,
        grouping: ExpenseGrouping,
        period: Period,
    ): List<ExpenseGroupTotal> =
        jdbc
            .sql(
                """
                select ${grouping.sqlKey} as grp,
                       sum($SIGNED_AMOUNT) as total,
                       count(*) as receipts
                from montra.receipts r
                where $USER_AND_PERIOD
                group by grp
                order by total desc
                """.trimIndent(),
            ).param("userId", userId)
            .param("from", period.from)
            .param("to", period.to)
            .query { rs, _ -> ExpenseGroupTotal(rs.getString("grp"), rs.getBigDecimal("total"), rs.getInt("receipts")) }
            .list()

    /** The group's receipts in the period, newest first. */
    fun findReceipts(
        userId: String,
        grouping: ExpenseGrouping,
        group: String,
        period: Period,
    ): List<ReceiptWithPhoto> =
        jdbc
            .sql(
                """
                select ${ReceiptRepository.COLUMNS}
                from montra.receipts r
                where $USER_AND_PERIOD and ${grouping.sqlKey} = :group
                order by $PURCHASE_TIME desc
                """.trimIndent(),
            ).param("userId", userId)
            .param("from", period.from)
            .param("to", period.to)
            .param("group", group)
            .query { rs, _ -> receipts.mapRow(rs) }
            .list()

    private companion object {
        const val PURCHASE_TIME = "coalesce(r.pos_time, r.created_at)"
        const val USER_AND_PERIOD = "r.user_id = :userId and $PURCHASE_TIME >= :from and $PURCHASE_TIME < :to"
        const val SIGNED_AMOUNT = "case when r.transaction_type = 'REFUND' then -r.total_amount else r.total_amount end"
    }
}
