package com.urosvesic.montra.api.category.service

import com.urosvesic.montra.api.category.client.JevCategoryClient
import com.urosvesic.montra.api.category.mapper.toCategorizationState
import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Categorizes a whole receipt with Jev. A Choice always names a winner, so an unsure
 * answer (low confidence) becomes OTHER. Jev errors are thrown (the caller retries via SQS).
 */
@Service
class ReceiptCategorizationService(
    private val jev: JevCategoryClient,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun categorize(receipt: FiscalReceipt): ReceiptCategory {
        val answer = jev.categorize(receipt.toCategorizationState())
        val category =
            ReceiptCategory.entries
                .firstOrNull { it.name == answer.value() }
                ?.takeIf { answer.confidence() >= MIN_CONFIDENCE }
                ?: ReceiptCategory.OTHER
        log.info(
            "Category merchant={} answer={} confidence={} category={}",
            receipt.header.businessName,
            answer.value(),
            answer.confidence(),
            category,
        )
        return category
    }

    private companion object {
        const val MIN_CONFIDENCE = 0.5
    }
}
