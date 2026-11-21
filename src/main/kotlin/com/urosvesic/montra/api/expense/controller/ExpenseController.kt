package com.urosvesic.montra.api.expense.controller

import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.service.ExpenseService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Monthly spending as a slim receipt list; the frontend groups it (category, merchant) and opens
 * a receipt's details via GET /receipts/{id}.
 * A receipt belongs to the month printed on it, wherever it is viewed from. `tz` is still accepted
 * (older frontends send it) but ignored.
 */
@RestController
@RequestMapping("/expenses")
class ExpenseController(
    private val expenses: ExpenseService,
) {
    @GetMapping
    fun monthly(
        @RequestParam month: String,
    ): MonthlyExpensesResponse = expenses.monthlyExpenses(month)
}
