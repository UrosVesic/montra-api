package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.expense.dto.ExpenseResponse
import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow

/** [rows] may hold one row past [limit]; that extra row only signals truncation. */
fun List<ExpenseRow>.toMonthlyResponse(limit: Int): MonthlyExpensesResponse =
    MonthlyExpensesResponse(
        expenses = take(limit).map { it.toResponse() },
        truncated = size > limit,
    )

fun ExpenseRow.toResponse() =
    ExpenseResponse(
        id = id,
        purchasedAt = purchasedAt,
        merchant = merchant,
        category = category?.name,
        categoryLabel = category?.label,
        amount = amount,
        status = status.name,
        hasPhoto = hasPhoto,
    )
