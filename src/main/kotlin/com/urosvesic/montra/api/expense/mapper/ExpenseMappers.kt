package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.currency.model.RateKey
import com.urosvesic.montra.api.currency.service.CurrencyConverter
import com.urosvesic.montra.api.expense.dto.ExpenseResponse
import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow
import java.time.ZoneId

/** [this] may hold one row past [limit]; that extra row only signals truncation. */
fun List<ExpenseRow>.toMonthlyResponse(
    limit: Int,
    converter: CurrencyConverter,
    zone: ZoneId,
    displayCurrency: String? = converter.target,
): MonthlyExpensesResponse =
    MonthlyExpensesResponse(
        currency = displayCurrency,
        expenses = take(limit).map { it.toResponse(converter, zone) },
        truncated = size > limit,
    )

fun ExpenseRow.toResponse(
    converter: CurrencyConverter,
    zone: ZoneId,
): ExpenseResponse {
    val converted = converter.convert(amount, currency, rateKey(zone).date)
    return ExpenseResponse(
        id = id,
        purchasedAt = purchasedAt,
        merchant = merchant,
        category = category?.name,
        categoryLabel = category?.label,
        amount = converted ?: amount,
        currency = if (converted != null) converter.target else currency,
        originalAmount = amount,
        originalCurrency = currency,
        converted = converted != null,
        status = status.name,
        hasPhoto = hasPhoto,
    )
}

/** The rate of the receipt's currency on its purchase date in the user's zone. */
fun ExpenseRow.rateKey(zone: ZoneId): RateKey = RateKey(currency, purchasedAt.atZoneSameInstant(zone).toLocalDate())
