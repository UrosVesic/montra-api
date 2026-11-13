package com.urosvesic.montra.api.receipt.repository

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.TransactionType
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptUpsertResult
import com.urosvesic.montra.api.receipt.repository.model.ReceiptWithPhoto
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.sql.ResultSet
import java.time.OffsetDateTime
import java.util.Optional
import java.util.UUID

/**
 * montra.receipts and montra.receipt_items, read and written as [ReceiptRow] / [ReceiptItemRow].
 * Every read is scoped to the user: another user's receipt is indistinguishable from a missing one.
 */
@Repository
class ReceiptRepository(
    private val jdbc: JdbcClient,
    private val jsonMapper: JsonMapper,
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
                    sdc_time, journal, verification_url, category)
                values (
                    :userId, :source, :status, :taxId, :businessName, :locationName, :address, :city,
                    :posTime, :invoiceType, :transactionType, cast(:payments as jsonb), :invoiceNumber,
                    :totalAmount, :sdcTime, :journal, :verificationUrl, :category)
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
            .param("payments", writePayments(row.payments))
            .param("invoiceNumber", row.invoiceNumber)
            .param("totalAmount", row.totalAmount)
            .param("sdcTime", row.sdcTime)
            .param("journal", row.journal)
            .param("verificationUrl", row.verificationUrl)
            .param("category", row.category?.name)
            .query { rs, _ -> ReceiptUpsertResult(rs.toReceiptRow(), rs.getBoolean("created")) }
            .single()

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
    fun mapRow(rs: ResultSet): ReceiptWithPhoto = ReceiptWithPhoto(rs.toReceiptRow(), rs.getBoolean("has_photo"))

    fun findIdByInvoiceNumber(
        userId: String,
        invoiceNumber: String,
    ): Optional<ReceiptRow> =
        jdbc
            .sql("select * from montra.receipts where user_id = :userId and invoice_number = :invoiceNumber")
            .param("userId", userId)
            .param("invoiceNumber", invoiceNumber)
            .query { rs, _ -> rs.toReceiptRow() }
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

    /** Locks the receipt row for the rest of the transaction; false if missing or another user's. */
    fun lockForUser(
        userId: String,
        receiptId: UUID,
    ): Boolean =
        jdbc
            .sql("select id from montra.receipts where id = :id and user_id = :userId for update")
            .param("id", receiptId)
            .param("userId", userId)
            .query { rs, _ -> rs.getObject("id", UUID::class.java) }
            .optional()
            .isPresent

    fun updateTotalAndStatus(
        receiptId: UUID,
        totalAmount: BigDecimal,
        status: ReceiptStatus,
    ) {
        jdbc
            .sql("update montra.receipts set total_amount = :total, status = :status where id = :id")
            .param("id", receiptId)
            .param("total", totalAmount)
            .param("status", status.name)
            .update()
    }

    /** Items grouped by receipt id, each list ordered by line number. */
    fun findItems(receiptIds: List<UUID>): Map<UUID, List<ReceiptItemRow>> {
        if (receiptIds.isEmpty()) return emptyMap()
        return jdbc
            .sql(
                """
                select id, receipt_id, line_no, name, gtin, quantity, unit_price, total,
                       tax_label, tax_rate, tax_base_amount, vat_amount
                from montra.receipt_items
                where receipt_id in (:ids)
                order by receipt_id, line_no
                """.trimIndent(),
            ).param("ids", receiptIds)
            .query { rs, _ -> rs.toReceiptItemRow() }
            .list()
            .groupBy { it.receiptId }
    }

    fun insertItem(item: ReceiptItemRow) {
        jdbc
            .sql(
                """
                insert into montra.receipt_items (
                    receipt_id, line_no, name, gtin, quantity, unit_price, total,
                    tax_label, tax_rate, tax_base_amount, vat_amount)
                values (
                    :receiptId, :lineNo, :name, :gtin, :quantity, :unitPrice, :total,
                    :taxLabel, :taxRate, :taxBaseAmount, :vatAmount)
                """.trimIndent(),
            ).param("receiptId", item.receiptId)
            .param("lineNo", item.lineNo)
            .param("name", item.name)
            .param("gtin", item.gtin)
            .param("quantity", item.quantity)
            .param("unitPrice", item.unitPrice)
            .param("total", item.total)
            .param("taxLabel", item.taxLabel)
            .param("taxRate", item.taxRate)
            .param("taxBaseAmount", item.taxBaseAmount)
            .param("vatAmount", item.vatAmount)
            .update()
    }

    /** Only the user-editable fields; gtin and tax amounts from the fiscal data are kept. */
    fun updateItem(item: ReceiptItemRow) {
        jdbc
            .sql(
                """
                update montra.receipt_items
                set name = :name, quantity = :quantity, unit_price = :unitPrice, total = :total,
                    tax_label = :taxLabel, tax_rate = :taxRate
                where id = :id
                """.trimIndent(),
            ).param("id", checkNotNull(item.id) { "updateItem needs a stored item" })
            .param("name", item.name)
            .param("quantity", item.quantity)
            .param("unitPrice", item.unitPrice)
            .param("total", item.total)
            .param("taxLabel", item.taxLabel)
            .param("taxRate", item.taxRate)
            .update()
    }

    fun deleteItems(
        receiptId: UUID,
        itemIds: Collection<UUID>,
    ) {
        if (itemIds.isEmpty()) return
        jdbc
            .sql("delete from montra.receipt_items where receipt_id = :receiptId and id in (:ids)")
            .param("receiptId", receiptId)
            .param("ids", itemIds)
            .update()
    }

    private fun ResultSet.toReceiptRow() =
        ReceiptRow(
            id = getObject("id", UUID::class.java),
            userId = getString("user_id"),
            source = ReceiptSource.valueOf(getString("source")),
            status = ReceiptStatus.valueOf(getString("status")),
            // lenient: an unknown/retired category reads as uncategorized instead of failing the request
            category = getString("category")?.let { name -> ReceiptCategory.entries.firstOrNull { it.name == name } },
            taxId = getString("tax_id"),
            businessName = getString("business_name"),
            locationName = getString("location_name"),
            address = getString("address"),
            city = getString("city"),
            posTime = getObject("pos_time", OffsetDateTime::class.java),
            invoiceType = InvoiceType.valueOf(getString("invoice_type")),
            transactionType = TransactionType.valueOf(getString("transaction_type")),
            payments = readPayments(getString("payments")),
            invoiceNumber = getString("invoice_number"),
            totalAmount = getBigDecimal("total_amount"),
            sdcTime = getObject("sdc_time", OffsetDateTime::class.java),
            journal = getString("journal"),
            verificationUrl = getString("verification_url"),
            createdAt = getObject("created_at", OffsetDateTime::class.java),
        )

    private fun ResultSet.toReceiptItemRow() =
        ReceiptItemRow(
            id = getObject("id", UUID::class.java),
            receiptId = getObject("receipt_id", UUID::class.java),
            lineNo = getInt("line_no"),
            name = getString("name"),
            gtin = getString("gtin"),
            quantity = getBigDecimal("quantity"),
            unitPrice = getBigDecimal("unit_price"),
            total = getBigDecimal("total"),
            taxLabel = getString("tax_label"),
            taxRate = getBigDecimal("tax_rate"),
            taxBaseAmount = getBigDecimal("tax_base_amount"),
            vatAmount = getBigDecimal("vat_amount"),
        )

    /** Maps, not Payment objects: no reflection needed in the native image. */
    private fun writePayments(payments: List<Payment>): String =
        jsonMapper.writeValueAsString(payments.map { mapOf("type" to it.type.name, "amount" to it.amount) })

    /** Read via the tree model (no reflection, native-friendly); unknown types are skipped. */
    private fun readPayments(json: String?): List<Payment> =
        json
            ?.let { jsonMapper.readTree(it) }
            ?.mapNotNull { node ->
                val type = PaymentType.entries.firstOrNull { it.name == node.path("type").asString() }
                type?.let { Payment(it, node.path("amount").decimalValue()) }
            }.orEmpty()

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
