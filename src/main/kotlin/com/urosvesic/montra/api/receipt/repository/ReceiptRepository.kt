package com.urosvesic.montra.api.receipt.repository

import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptUpsertResult
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.util.Optional
import java.util.UUID

/**
 * montra.receipts read and written as [ReceiptRow].
 * Every read is scoped to the user: another user's receipt is indistinguishable from a missing one.
 */
@Repository
class ReceiptRepository(
    private val jdbc: JdbcClient,
    private val rowMapper: ReceiptRowMapper,
) {
    /**
     * Inserts the receipt, or returns the user's existing receipt with this invoice number.
     * The conflict branch is a no-op update only so that `returning` yields the existing row;
     * `xmax = 0` is true only for a freshly inserted row.
     */
    fun upsert(row: ReceiptRow): ReceiptUpsertResult =
        jdbc
            .sql(
                """
                insert into montra.receipts (
                    user_id, source, status, tax_id, business_name, location_name, address, city,
                    pos_time, invoice_type, transaction_type, payments, invoice_number, total_amount,
                    sdc_time, journal, verification_url, category, currency, purchase_local)
                values (
                    :userId, :source, :status, :taxId, :businessName, :locationName, :address, :city,
                    :posTime, :invoiceType, :transactionType, cast(:payments as jsonb), :invoiceNumber,
                    :totalAmount, :sdcTime, :journal, :verificationUrl, :category, :currency, :purchaseLocal)
                on conflict (user_id, invoice_number)
                do update set invoice_number = excluded.invoice_number
                returning *, (xmax = 0) as created
                """.trimIndent(),
            ).param("userId", row.userId)
            .param("source", row.source.name)
            .param("status", row.status.name)
            .param("taxId", row.taxId)
            .param("businessName", row.businessName)
            .param("locationName", row.locationName)
            .param("address", row.address)
            .param("city", row.city)
            .param("posTime", row.posTime)
            .param("invoiceType", row.invoiceType.name)
            .param("transactionType", row.transactionType.name)
            .param("payments", rowMapper.writePayments(row.payments))
            .param("invoiceNumber", row.invoiceNumber)
            .param("totalAmount", row.totalAmount)
            .param("sdcTime", row.sdcTime)
            .param("journal", row.journal)
            .param("verificationUrl", row.verificationUrl)
            .param("category", row.category?.name)
            .param("currency", row.currency)
            .param("purchaseLocal", row.purchaseLocal)
            .query { rs, _ -> ReceiptUpsertResult(rowMapper.map(rs), rs.getBoolean("created")) }
            .single()

    fun findIdByInvoiceNumber(
        userId: String,
        invoiceNumber: String,
    ): Optional<ReceiptRow> =
        jdbc
            .sql("select * from montra.receipts where user_id = :userId and invoice_number = :invoiceNumber")
            .param("userId", userId)
            .param("invoiceNumber", invoiceNumber)
            .query { rs, _ -> rowMapper.map(rs) }
            .optional()

    fun existsForUser(
        userId: String,
        receiptId: UUID,
    ): Boolean =
        jdbc
            .sql("select exists(select 1 from montra.receipts where id = :id and user_id = :userId)")
            .param("id", receiptId)
            .param("userId", userId)
            .query(Boolean::class.java)
            .single()

    /** Loads and locks the receipt row for the rest of the transaction; null if missing or another user's. */
    fun findForUpdate(
        userId: String,
        receiptId: UUID,
    ): ReceiptRow? =
        jdbc
            .sql("select * from montra.receipts where id = :id and user_id = :userId for update")
            .param("id", receiptId)
            .param("userId", userId)
            .query { rs, _ -> rowMapper.map(rs) }
            .optional()
            .orElse(null)

    /** Writes the user-editable columns of [row] (matched by id) and returns the stored row. */
    fun update(row: ReceiptRow): ReceiptRow =
        jdbc
            .sql(
                """
                update montra.receipts set
                    status = :status, category = :category, business_name = :businessName,
                    location_name = :locationName, address = :address, city = :city, pos_time = :posTime,
                    purchase_local = :purchaseLocal,
                    transaction_type = :transactionType, payments = cast(:payments as jsonb),
                    total_amount = :totalAmount, currency = :currency
                where id = :id
                returning *
                """.trimIndent(),
            ).param("id", checkNotNull(row.id))
            .param("status", row.status.name)
            .param("category", row.category?.name)
            .param("businessName", row.businessName)
            .param("locationName", row.locationName)
            .param("address", row.address)
            .param("city", row.city)
            .param("posTime", row.posTime)
            .param("purchaseLocal", row.purchaseLocal)
            .param("transactionType", row.transactionType.name)
            .param("payments", rowMapper.writePayments(row.payments))
            .param("totalAmount", row.totalAmount)
            .param("currency", row.currency)
            .query { rs, _ -> rowMapper.map(rs) }
            .single()
}
