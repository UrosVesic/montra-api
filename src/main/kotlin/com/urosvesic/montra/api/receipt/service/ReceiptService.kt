package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.category.service.ReceiptCategorizationService
import com.urosvesic.montra.api.currency.model.Currency
import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ExistingReceiptItem
import com.urosvesic.montra.api.receipt.dto.NewReceiptItem
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptRequest
import com.urosvesic.montra.api.receipt.mapper.toFiscalReceipt
import com.urosvesic.montra.api.receipt.mapper.toItemRow
import com.urosvesic.montra.api.receipt.mapper.toPayment
import com.urosvesic.montra.api.receipt.mapper.toReceiptItem
import com.urosvesic.montra.api.receipt.mapper.toReceiptItemRow
import com.urosvesic.montra.api.receipt.mapper.toReceiptItemRowUpdate
import com.urosvesic.montra.api.receipt.mapper.toReceiptRow
import com.urosvesic.montra.api.receipt.mapper.toResponse
import com.urosvesic.montra.api.receipt.mapper.withUpdate
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.repository.ReceiptItemRepository
import com.urosvesic.montra.api.receipt.repository.ReceiptRepository
import com.urosvesic.montra.api.receipt.repository.ReceiptWithPhotoRepository
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptUpsertResult
import com.urosvesic.montra.api.security.currentUserId
import com.urosvesic.montra.api.suf.client.SufClient
import com.urosvesic.montra.api.suf.client.model.SufVerificationUrl
import com.urosvesic.montra.api.web.NotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

@Service
class ReceiptService(
    private val receiptRepository: ReceiptRepository,
    private val receiptWithPhotoRepository: ReceiptWithPhotoRepository,
    private val receiptItemRepository: ReceiptItemRepository,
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
        val verificationUrl = SufVerificationUrl.of(request.verificationUrl)
        val (token, invoiceNumber) = sufClient.getTokenAndInvoiceNumber(verificationUrl)
        val (sufDetails, sufItems) =
            runBlocking(Dispatchers.IO) {
                val sufDetailsDeferred = async { sufClient.getReceiptDetails(verificationUrl) }
                val sufItemsDeferred = async { sufClient.getReceiptItems(invoiceNumber, token) }

                sufDetailsDeferred.await() to sufItemsDeferred.await()
            }
        val receipt = sufDetails.toFiscalReceipt(verificationUrl.uri.toString(), sufItems)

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
            items(saved.id!!)
                .let { saved.toResponse(it) }
                .let { CreateReceiptResponse(it, created) }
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
            receiptItemRepository.insertItem(
                item.toItemRow(receiptId, index + 1),
            )
        }
    }

    /**
     * Manual correction: full replace of the editable header fields (category, merchant, location,
     * purchase time, transaction type, payments, total) and sync of the items with [UpdateReceiptRequest.items]:
     * items with an id are updated, items without one are appended, stored items missing from the list
     * are deleted. The status is recomputed, so a NEEDS_REVIEW receipt becomes COMPLETE once it adds up.
     */
    fun update(
        receiptId: UUID,
        request: UpdateReceiptRequest,
    ): ReceiptResponse {
        val newItems = request.items.filterIsInstance<NewReceiptItem>()
        val editedItems = request.items.filterIsInstance<ExistingReceiptItem>()
        val editedItemIds = editedItems.map { it.id }.toSet()
        require(editedItemIds.size == editedItems.size) { "Duplicate item id" }
        request.currency?.let { require(Currency.isSupported(it)) { "Unsupported currency: $it" } }
        val payments = request.payments.map { it.toPayment() }
        val status = validation.validate(request.totalAmount, request.items.map { it.toReceiptItem() }, payments)

        return transactions.execute {
            val stored =
                receiptRepository.findForUpdate(currentUserId(), receiptId)
                    ?: throw NotFoundException("Receipt not found.", "RECEIPT_NOT_FOUND")
            val storedItems = receiptItemRepository.findItemsByReceiptId(receiptId)
            requireItemsBelongTo(receiptId, storedItems, editedItemIds)
            val updated = receiptRepository.update(stored.withUpdate(request, status))
            val items = syncItems(receiptId, storedItems, editedItemIds, editedItems, newItems)
            updated.toResponse(items, receiptWithPhotoRepository.hasPhoto(receiptId))
        }
    }

    private fun requireItemsBelongTo(
        receiptId: UUID,
        storedItems: List<ReceiptItemRow>,
        requestedIds: Set<UUID>,
    ) {
        val storedIds = storedItems.mapNotNull { it.id }.toSet()
        requestedIds.firstOrNull { it !in storedIds }?.let {
            throw NotFoundException("One of the items no longer exists. Reload the receipt and try again.", "RECEIPT_ITEM_NOT_FOUND")
        }
    }

    /**
     * Existing items keep their line_no (no renumbering, no unique-constraint clashes); new ones go last.
     * Returns the receipt's items after the sync, ordered by line_no: every surviving item is either
     * updated or inserted here, because stored items missing from the request are deleted.
     */
    private fun syncItems(
        receiptId: UUID,
        storedItems: List<ReceiptItemRow>,
        requestedIds: Set<UUID>,
        editedItems: List<ExistingReceiptItem>,
        newItems: List<NewReceiptItem>,
    ): List<ReceiptItemRow> {
        receiptItemRepository.deleteItems(receiptId, storedItems.mapNotNull { it.id }.toSet() - requestedIds)
        val updated = editedItems.map { receiptItemRepository.updateItem(it.id, it.toReceiptItemRowUpdate()) }
        val nextLineNo = (storedItems.maxOfOrNull { it.lineNo } ?: 0) + 1
        val inserted =
            newItems.mapIndexed { i, item ->
                receiptItemRepository.insertItem(item.toReceiptItemRow(receiptId, nextLineNo + i))
            }
        return (updated + inserted).sortedBy { it.lineNo }
    }

    fun get(receiptId: UUID): ReceiptResponse =
        receiptWithPhotoRepository
            .findById(currentUserId(), receiptId)
            ?.let { receiptWithPhoto ->
                val items = items(receiptId)
                receiptWithPhoto.receipt.toResponse(items, receiptWithPhoto.hasPhoto)
            } ?: throw NotFoundException("Receipt not found.", "RECEIPT_NOT_FOUND")

    fun items(receiptId: UUID) =
        receiptItemRepository
            .findItemsByReceiptIds(listOf(receiptId))
            .values
            .flatten()

    fun requireOwned(receiptId: UUID) {
        if (!receiptRepository.existsForUser(currentUserId(), receiptId)) throw NotFoundException("Receipt not found.", "RECEIPT_NOT_FOUND")
    }

    private fun categorizeOrNull(receipt: FiscalReceipt): ReceiptCategory? =
        try {
            categorization.categorize(receipt)
        } catch (e: Exception) {
            log.warn("Categorization failed, saving uncategorized merchant={}", receipt.header.businessName, e)
            null
        }
}
