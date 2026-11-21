package com.urosvesic.montra.api.receipt.repository

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.TransactionType
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.sql.ResultSet
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

/** Reads/writes `montra.receipts` columns; shared by [ReceiptRepository] and [ReceiptWithPhotoRepository]. */
@Component
class ReceiptRowMapper(
    private val jsonMapper: JsonMapper,
) {
    fun map(rs: ResultSet): ReceiptRow =
        with(rs) {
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
                purchaseLocal = getObject("purchase_local", LocalDateTime::class.java),
                invoiceType = InvoiceType.valueOf(getString("invoice_type")),
                transactionType = TransactionType.valueOf(getString("transaction_type")),
                payments = readPayments(getString("payments")),
                invoiceNumber = getString("invoice_number"),
                totalAmount = getBigDecimal("total_amount"),
                currency = getString("currency"),
                sdcTime = getObject("sdc_time", OffsetDateTime::class.java),
                journal = getString("journal"),
                verificationUrl = getString("verification_url"),
                createdAt = getObject("created_at", OffsetDateTime::class.java),
            )
        }

    /** Maps, not Payment objects: no reflection needed in the native image. */
    fun writePayments(payments: List<Payment>): String =
        jsonMapper.writeValueAsString(payments.map { mapOf("type" to it.type.name, "amount" to it.amount) })

    /** Read via the tree model (no reflection, native-friendly); unknown types are skipped. */
    private fun readPayments(json: String?): List<Payment> =
        json
            ?.let { jsonMapper.readTree(it) }
            ?.mapNotNull { node ->
                val type = PaymentType.entries.firstOrNull { it.name == node.path("type").asString() }
                type?.let { Payment(it, node.path("amount").decimalValue()) }
            }.orEmpty()
}
