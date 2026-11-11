package com.urosvesic.montra.api.receipt.mapper

import com.urosvesic.montra.api.receipt.model.Payment

/** Shape stored in receipts.payments (jsonb): [{"type":"CARD","amount":149.40}] */
fun List<Payment>.toJsonRows(): List<Map<String, Any>> =
    map { mapOf("type" to it.type.name, "amount" to it.amount) }
