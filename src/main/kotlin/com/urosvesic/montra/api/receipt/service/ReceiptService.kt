package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.category.service.ReceiptCategorizationService
import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptItem
import com.urosvesic.montra.api.receipt.mapper.toJsonRows
import com.urosvesic.montra.api.receipt.mapper.toReceiptItem
import com.urosvesic.montra.api.receipt.mapper.toReceiptRow
import com.urosvesic.montra.api.receipt.mapper.toFiscalReceipt
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.StoredReceipt
import com.urosvesic.montra.api.receipt.model.StoredReceiptItem
import com.urosvesic.montra.api.receipt.repository.ReceiptRepository
import com.urosvesic.montra.api.suf.client.SufClient
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import com.urosvesic.montra.api.web.NotFoundException
import java.math.BigDecimal
import java.net.URI
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper

@Service
class ReceiptService(
    private val receiptRepository: ReceiptRepository,
    private val validation: ReceiptValidationService,
    private val categorization: ReceiptCategorizationService,
    private val jsonMapper: JsonMapper,
    private val transactions: TransactionTemplate,
    private val sufClient: SufClient
) {

    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * Saves a receipt the frontend read from the fiscal QR code. Jev runs before the
     * transaction (no DB connection held during the HTTP call); if it fails, the receipt is
     * saved uncategorized rather than failing the user's request.
     */
    fun createFromQr(userId: String, request: ImportReceiptRequest): CreateReceiptResponse {
        requireSufUrl(request.verificationUrl)
        val receipt = sufClient.getReceiptDetails(request.verificationUrl).toFiscalReceipt(request.verificationUrl)

        receiptRepository.findIdByInvoiceNumber(userId, receipt.header.invoiceNumber)?.let {
            return CreateReceiptResponse(it, created = false)
        }

        val status = validation.validate(receipt)
        val category = categorizeOrNull(receipt)
        val paymentsJson = jsonMapper.writeValueAsString(receipt.header.payments.toJsonRows())

        return transactions.execute {
            val newId = receiptRepository.insertIfAbsent(
                receipt.toReceiptRow(userId, ReceiptSource.FRONTEND_QR, status, category, paymentsJson),
            )
            if (newId == null) {
                // a concurrent request saved the same invoice first
                val existingId =
                    checkNotNull(receiptRepository.findIdByInvoiceNumber(userId, receipt.header.invoiceNumber))
                CreateReceiptResponse(existingId, created = false)
            } else {
                receipt.items.forEachIndexed { index, item -> receiptRepository.insertItem(newId, index + 1, item) }
                CreateReceiptResponse(newId, created = true)
            }
        }
    }

    /**
     * Manual correction: sets the total and syncs the items with [items] (the full desired
     * list). Items with an id are updated only if a field changed, items without an id are
     * appended, existing items missing from the list are deleted. Negative prices (discount
     * lines) are allowed. The status is recomputed, so a NEEDS_REVIEW receipt becomes
     * COMPLETE once its items add up to the total.
     */
    fun update(
        userId: String,
        receiptId: UUID,
        totalAmount: BigDecimal,
        items: List<UpdateReceiptItem>
    ): StoredReceipt {
        val requested = items.map { it.id to it.toReceiptItem() }
        val ids = requested.mapNotNull { it.first }
        require(ids.size == ids.toSet().size) { "Duplicate item id" }
        val status = validation.validate(totalAmount, requested.map { it.second })

        transactions.executeWithoutResult {
            if (!receiptRepository.lockForUser(userId, receiptId)) throw NotFoundException("Receipt not found")
            val existing = receiptRepository.findItems(listOf(receiptId))[receiptId].orEmpty().associateBy { it.id }
            require(existing.keys.containsAll(ids)) { "Unknown item id" }

            receiptRepository.updateTotalAndStatus(receiptId, totalAmount, status)
            receiptRepository.deleteItems(receiptId, existing.keys - ids.toSet())
            // existing items keep their line_no (no renumbering, no unique-constraint clashes); new ones go last
            var nextLineNo = (existing.values.maxOfOrNull { it.lineNo } ?: 0) + 1
            requested.forEach { (id, item) ->
                when {
                    id == null -> receiptRepository.insertItem(receiptId, nextLineNo++, item)
                    existing.getValue(id).differsFrom(item) -> receiptRepository.updateItem(id, item)
                }
            }
        }
        return get(userId, receiptId)
    }

    fun get(userId: String, receiptId: UUID): StoredReceipt =
        findWithItems(userId, listOf(receiptId)).firstOrNull()
            ?: throw NotFoundException("Receipt not found")

    /** Receipts with their items, in the order of [ids]; ids of other users are dropped. */
    fun findWithItems(userId: String, ids: List<UUID>): List<StoredReceipt> {
        val receipts = receiptRepository.findByIds(userId, ids)
        val items = receiptRepository.findItems(receipts.map { it.id })
        return receipts.map { it.copy(items = items[it.id].orEmpty()) }
    }

    fun requireOwned(userId: String, receiptId: UUID) {
        if (!receiptRepository.existsForUser(userId, receiptId)) throw NotFoundException("Receipt not found")
    }

    private fun StoredReceiptItem.differsFrom(item: ReceiptItem): Boolean =
        name != item.name ||
                quantity.compareTo(item.quantity) != 0 ||
                unitPrice.compareTo(item.unitPrice) != 0 ||
                total.compareTo(item.total) != 0 ||
                taxLabel != item.taxLabel ||
                !sameDecimal(taxRate, item.taxRate)

    private fun sameDecimal(a: BigDecimal?, b: BigDecimal?): Boolean =
        if (a == null || b == null) a == b else a.compareTo(b) == 0

    private fun categorizeOrNull(receipt: FiscalReceipt): ReceiptCategory? =
        try {
            categorization.categorize(receipt)
        } catch (e: Exception) {
            log.warn("Categorization failed, saving uncategorized merchant={}", receipt.header.businessName, e)
            null
        }

    private fun requireSufUrl(url: String?) {
        val uri = url?.let { runCatching { URI(it) }.getOrNull() }
        require(uri != null && uri.scheme == "https" && uri.host == SUF_HOST) {
            "verificationUrl must be an https://$SUF_HOST link"
        }
    }

    private companion object {
        const val SUF_HOST = "suf.purs.gov.rs"
    }
}
