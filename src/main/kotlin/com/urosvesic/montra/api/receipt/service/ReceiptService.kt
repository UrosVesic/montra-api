package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.category.service.ReceiptCategorizationService
import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptRequest
import com.urosvesic.montra.api.receipt.mapper.toDetails
import com.urosvesic.montra.api.receipt.mapper.toFiscalReceipt
import com.urosvesic.montra.api.receipt.mapper.toItemRow
import com.urosvesic.montra.api.receipt.mapper.toReceiptItem
import com.urosvesic.montra.api.receipt.mapper.toReceiptRow
import com.urosvesic.montra.api.receipt.mapper.toResponse
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.ReceiptDetails
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.repository.ReceiptRepository
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptUpsertResult
import com.urosvesic.montra.api.receipt.repository.model.ReceiptWithPhoto
import com.urosvesic.montra.api.security.currentUserId
import com.urosvesic.montra.api.suf.client.SufClient
import com.urosvesic.montra.api.web.NotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.net.URI
import java.util.UUID

@Service
class ReceiptService(
    private val receiptRepository: ReceiptRepository,
    private val validation: ReceiptValidationService,
    private val categorization: ReceiptCategorizationService,
    private val transactions: TransactionTemplate,
    private val sufClient: SufClient,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * Saves a receipt the frontend read from the fiscal QR code. Jev runs before the
     * transaction (no DB connection held during the HTTP call); if it fails, the receipt is
     * saved uncategorized rather than failing the user's request.
     */
    fun createFromQr(request: ImportReceiptRequest): CreateReceiptResponse {
        requireSufUrl(request.verificationUrl)
        val (token, invoiceNumber) = sufClient.getTokenAndInvoiceNumber(request.verificationUrl)
        val (sufDetails, sufItems) =
            runBlocking(Dispatchers.IO) {
                val sufDetailsDeferred = async { sufClient.getReceiptDetails(request.verificationUrl) }
                val sufItemsDeferred = async { sufClient.getReceiptItems(invoiceNumber, token) }

                sufDetailsDeferred.await() to sufItemsDeferred.await()
            }
        val receipt = sufDetails.toFiscalReceipt(request.verificationUrl, sufItems)

        val status = validation.validate(receipt)
        val category = categorizeOrNull(receipt)

        return transactions.execute {
            val (saved, created) =
                getOrUpsert(
                    receipt.toReceiptRow(currentUserId(), ReceiptSource.FRONTEND_QR, status, category),
                )
            // not created: a concurrent request saved the same invoice first
            if (created) {
                saveItems(receipt.items, saved.id!!)
            }
            CreateReceiptResponse(saved.id!!, created)
        }
    }

    fun getOrUpsert(receiptRow: ReceiptRow): ReceiptUpsertResult =
        receiptRepository
            .findIdByInvoiceNumber(receiptRow.userId, receiptRow.invoiceNumber)
            .map { ReceiptUpsertResult(it, false) }
            .orElseGet { receiptRepository.upsert(receiptRow) }

    fun saveItems(
        items: List<ReceiptItem>,
        receiptId: UUID,
    ) {
        items.forEachIndexed { index, item ->
            receiptRepository.insertItem(
                item.toItemRow(receiptId, index + 1),
            )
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
        receiptId: UUID,
        request: UpdateReceiptRequest,
    ): ReceiptResponse {
        val totalAmount = request.totalAmount
        val requested = request.items.map { it.id to it.toReceiptItem() }
        val ids = requested.mapNotNull { it.first }
        require(ids.size == ids.toSet().size) { "Duplicate item id" }
        val status = validation.validate(totalAmount, requested.map { it.second })

        transactions.executeWithoutResult {
            if (!receiptRepository.lockForUser(currentUserId(), receiptId)) throw NotFoundException("Receipt not found")
            val existing =
                receiptRepository
                    .findItems(listOf(receiptId))[receiptId]
                    .orEmpty()
                    .associateBy { checkNotNull(it.id) }
            require(existing.keys.containsAll(ids)) { "Unknown item id" }

            receiptRepository.updateTotalAndStatus(receiptId, totalAmount, status)
            receiptRepository.deleteItems(receiptId, existing.keys - ids.toSet())
            // existing items keep their line_no (no renumbering, no unique-constraint clashes); new ones go last
            var nextLineNo = (existing.values.maxOfOrNull { it.lineNo } ?: 0) + 1
            requested.forEach { (id, item) ->
                when {
                    id == null -> {
                        receiptRepository.insertItem(item.toItemRow(receiptId, nextLineNo++))
                    }

                    existing.getValue(id).differsFrom(item) -> {
                        receiptRepository.updateItem(
                            item.toItemRow(receiptId, existing.getValue(id).lineNo).copy(id = id),
                        )
                    }
                }
            }
        }
        return get(receiptId)
    }

    fun get(receiptId: UUID): ReceiptResponse =
        withItems(receiptRepository.findByIds(currentUserId(), listOf(receiptId))).firstOrNull()?.toResponse()
            ?: throw NotFoundException("Receipt not found")

    /** Adds the items (one query) to already loaded receipts, keeping their order. */
    fun withItems(receipts: List<ReceiptWithPhoto>): List<ReceiptDetails> {
        val items = receiptRepository.findItems(receipts.map { it.receipt.id!! })
        return receipts.map { it.toDetails(items[it.receipt.id].orEmpty()) }
    }

    fun requireOwned(receiptId: UUID) {
        if (!receiptRepository.existsForUser(currentUserId(), receiptId)) throw NotFoundException("Receipt not found")
    }

    private fun ReceiptItemRow.differsFrom(item: ReceiptItem): Boolean =
        name != item.name ||
            quantity.compareTo(item.quantity) != 0 ||
            unitPrice.compareTo(item.unitPrice) != 0 ||
            total.compareTo(item.total) != 0 ||
            taxLabel != item.taxLabel ||
            !sameDecimal(taxRate, item.taxRate)

    private fun sameDecimal(
        a: BigDecimal?,
        b: BigDecimal?,
    ): Boolean = if (a == null || b == null) a == b else a.compareTo(b) == 0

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
