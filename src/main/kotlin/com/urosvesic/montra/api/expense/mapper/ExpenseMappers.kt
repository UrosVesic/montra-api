package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.currency.model.RateKey
import com.urosvesic.montra.api.currency.service.CurrencyConverter
import com.urosvesic.montra.api.expense.dto.ExpenseResponse
import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow

/** [this] may hold one row past [limit]; that extra row only signals truncation. */
fun List<ExpenseRow>.toMonthlyResponse(
    limit: Int,
    converter: CurrencyConverter,
    displayCurrency: String? = converter.target,
): MonthlyExpensesResponse =
    MonthlyExpensesResponse(
        currency = displayCurrency,
        expenses = take(limit).map { it.toResponse(converter) },
        truncated = size > limit,
    )

fun ExpenseRow.toResponse(converter: CurrencyConverter): ExpenseResponse {
    val converted = converter.convert(amount, currency, rateKey().date)
    return ExpenseResponse(
        id = id,
        purchasedAt = purchasedAt,
        purchasedLocal = purchasedLocal,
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

/** The rate of the receipt's currency on its purchase date, as printed on the receipt. */
fun ExpenseRow.rateKey(): RateKey = RateKey(currency, purchasedLocal.toLocalDate())
