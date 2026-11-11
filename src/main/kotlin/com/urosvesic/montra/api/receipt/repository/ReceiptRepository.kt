package com.urosvesic.montra.api.receipt.repository

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.StoredReceipt
import com.urosvesic.montra.api.receipt.model.StoredReceiptItem
import java.math.BigDecimal
import java.sql.ResultSet
import java.time.OffsetDateTime
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper

/** Every read is scoped to the user: another user's receipt is indistinguishable from a missing one. */
@Repository
class ReceiptRepository(
    private val jdbc: JdbcClient,
    private val jsonMapper: JsonMapper,
) {

    /** Returns the new id, or null if the user already has a receipt with this invoice number. */
    fun insertIfAbsent(
        userId: String,
        source: ReceiptSource,
        status: ReceiptStatus,
        category: ReceiptCategory?,
        receipt: FiscalReceipt,
        paymentsJson: String,
    ): UUID? {
        val h = receipt.header
        return jdbc.sql(
            """
            insert into montra.receipts (
                user_id, source, status, tax_id, business_name, location_name, address, city,
                pos_time, invoice_type, transaction_type, payments, invoice_number, total_amount,
                sdc_time, journal, verification_url, category)
            values (
                :userId, :source, :status, :taxId, :businessName, :locationName, :address, :city,
                :posTime, :invoiceType, :transactionType, cast(:payments as jsonb), :invoiceNumber,
                :totalAmount, :sdcTime, :journal, :verificationUrl, :category)
            on conflict (user_id, invoice_number) where invoice_number is not null do nothing
            returning id
            """.trimIndent(),
        )
            .param("userId", userId)
            .param("source", source.name)
            .param("status", status.name)
            .param("taxId", h.taxId)
            .param("businessName", h.businessName)
            .param("locationName", h.locationName)
            .param("address", h.address)
            .param("city", h.city)
            .param("posTime", h.posTime)
            .param("invoiceType", h.invoiceType.name)
            .param("transactionType", h.transactionType.name)
            .param("payments", paymentsJson)
            .param("invoiceNumber", h.invoiceNumber)
            .param("totalAmount", h.totalAmount)
            .param("sdcTime", h.sdcTime)
            .param("journal", receipt.journal)
            .param("verificationUrl", receipt.verificationUrl)
            .param("category", category?.name)
            .query { rs, _ -> rs.getObject("id", UUID::class.java) }
            .optional()
            .orElse(null)
    }

    fun findIdByInvoiceNumber(userId: String, invoiceNumber: String): UUID? =
        jdbc.sql("select id from montra.receipts where user_id = :userId and invoice_number = :invoiceNumber")
            .param("userId", userId)
            .param("invoiceNumber", invoiceNumber)
            .query { rs, _ -> rs.getObject("id", UUID::class.java) }
            .optional()
            .orElse(null)

    fun insertItem(receiptId: UUID, lineNo: Int, item: ReceiptItem) {
        jdbc.sql(
            """
            insert into montra.receipt_items (
                receipt_id, line_no, name, gtin, quantity, unit_price, total,
                tax_label, tax_rate, tax_base_amount, vat_amount)
            values (
                :receiptId, :lineNo, :name, :gtin, :quantity, :unitPrice, :total,
                :taxLabel, :taxRate, :taxBaseAmount, :vatAmount)
            """.trimIndent(),
        )
            .param("receiptId", receiptId)
            .param("lineNo", lineNo)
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

    /** Locks the receipt row for the rest of the transaction; false if missing or another user's. */
    fun lockForUser(userId: String, receiptId: UUID): Boolean =
        jdbc.sql("select id from montra.receipts where id = :id and user_id = :userId for update")
            .param("id", receiptId)
            .param("userId", userId)
            .query { rs, _ -> rs.getObject("id", UUID::class.java) }
            .optional()
            .isPresent

    fun updateTotalAndStatus(receiptId: UUID, totalAmount: BigDecimal, status: ReceiptStatus) {
        jdbc.sql("update montra.receipts set total_amount = :total, status = :status where id = :id")
            .param("id", receiptId)
            .param("total", totalAmount)
            .param("status", status.name)
            .update()
    }

    /** Only the user-editable fields; gtin and tax amounts from the fiscal data are kept. */
    fun updateItem(itemId: UUID, item: ReceiptItem) {
        jdbc.sql(
            """
            update montra.receipt_items
            set name = :name, quantity = :quantity, unit_price = :unitPrice, total = :total,
                tax_label = :taxLabel, tax_rate = :taxRate
            where id = :id
            """.trimIndent(),
        )
            .param("id", itemId)
            .param("name", item.name)
            .param("quantity", item.quantity)
            .param("unitPrice", item.unitPrice)
            .param("total", item.total)
            .param("taxLabel", item.taxLabel)
            .param("taxRate", item.taxRate)
            .update()
    }

    fun deleteItems(receiptId: UUID, itemIds: Collection<UUID>) {
        if (itemIds.isEmpty()) return
        jdbc.sql("delete from montra.receipt_items where receipt_id = :receiptId and id in (:ids)")
            .param("receiptId", receiptId)
            .param("ids", itemIds)
            .update()
    }

    fun existsForUser(userId: String, receiptId: UUID): Boolean =
        jdbc.sql("select exists(select 1 from montra.receipts where id = :id and user_id = :userId)")
            .param("id", receiptId)
            .param("userId", userId)
            .query(Boolean::class.java)
            .single()

    /** Receipts without items, in the order of [ids]. */
    fun findByIds(userId: String, ids: List<UUID>): List<StoredReceipt> {
        if (ids.isEmpty()) return emptyList()
        val byId = jdbc.sql(
            """
            select r.id, r.source, r.status, r.category, r.business_name, r.location_name, r.address,
                   r.city, r.pos_time, r.transaction_type, r.payments::text as payments, r.invoice_number,
                   r.total_amount, r.verification_url, r.created_at,
                   exists(select 1 from montra.receipt_attachments a where a.receipt_id = r.id) as has_photo
            from montra.receipts r
            where r.user_id = :userId and r.id in (:ids)
            """.trimIndent(),
        )
            .param("userId", userId)
            .param("ids", ids)
            .query { rs, _ -> rs.toStoredReceipt() }
            .list()
            .associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    fun findItems(receiptIds: List<UUID>): Map<UUID, List<StoredReceiptItem>> {
        if (receiptIds.isEmpty()) return emptyMap()
        return jdbc.sql(
            """
            select id, receipt_id, line_no, name, quantity, unit_price, total, tax_label, tax_rate
            from montra.receipt_items
            where receipt_id in (:ids)
            order by receipt_id, line_no
            """.trimIndent(),
        )
            .param("ids", receiptIds)
            .query { rs, _ ->
                rs.getObject("receipt_id", UUID::class.java) to StoredReceiptItem(
                    id = rs.getObject("id", UUID::class.java),
                    lineNo = rs.getInt("line_no"),
                    name = rs.getString("name"),
                    quantity = rs.getBigDecimal("quantity"),
                    unitPrice = rs.getBigDecimal("unit_price"),
                    total = rs.getBigDecimal("total"),
                    taxLabel = rs.getString("tax_label"),
                    taxRate = rs.getBigDecimal("tax_rate"),
                )
            }
            .list()
            .groupBy({ it.first }, { it.second })
    }

    private fun ResultSet.toStoredReceipt() = StoredReceipt(
        id = getObject("id", UUID::class.java),
        source = getString("source"),
        status = getString("status"),
        category = getString("category"),
        businessName = getString("business_name"),
        locationName = getString("location_name"),
        address = getString("address"),
        city = getString("city"),
        posTime = getObject("pos_time", OffsetDateTime::class.java),
        transactionType = getString("transaction_type"),
        payments = parsePayments(getString("payments")),
        invoiceNumber = getString("invoice_number"),
        totalAmount = getBigDecimal("total_amount"),
        verificationUrl = getString("verification_url"),
        createdAt = getObject("created_at", OffsetDateTime::class.java),
        hasPhoto = getBoolean("has_photo"),
    )

    /** [{"type":"CARD","amount":149.40}], read via the tree model (no reflection, native-friendly). */
    private fun parsePayments(json: String?): List<Payment> =
        json?.let { jsonMapper.readTree(it) }
            ?.mapNotNull { node ->
                val type = PaymentType.entries.firstOrNull { it.name == node.path("type").asString() }
                type?.let { Payment(it, node.path("amount").decimalValue()) }
            }
            .orEmpty()
}
