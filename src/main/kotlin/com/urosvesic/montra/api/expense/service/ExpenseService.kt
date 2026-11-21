package com.urosvesic.montra.api.expense.service

import com.urosvesic.montra.api.currency.model.Currency
import com.urosvesic.montra.api.currency.service.CurrencyConverter
import com.urosvesic.montra.api.currency.service.FxRateService
import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.mapper.rateKey
import com.urosvesic.montra.api.expense.mapper.toMonthlyResponse
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.expense.repository.ExpenseRepository
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow
import com.urosvesic.montra.api.profile.service.UserProfileService
import com.urosvesic.montra.api.security.currentUserId
import com.urosvesic.montra.api.web.BadRequestException
import org.springframework.stereotype.Service
import java.time.YearMonth
import java.time.format.DateTimeParseException

@Service
class ExpenseService(
    private val expenseRepository: ExpenseRepository,
    private val profiles: UserProfileService,
    private val fxRates: FxRateService,
) {
    /** The month's receipts, amounts converted into the user's profile currency, for the dashboard, newest first, capped at [MAX_EXPENSES]. */
    fun monthlyExpenses(month: String): MonthlyExpensesResponse {
        val rows = expenseRepository.findInPeriod(currentUserId(), monthPeriod(month), MAX_EXPENSES + 1)
        val displayCurrency = profiles.currency()
        // no display currency: still convert to RSD, only so the frontend can size chart slices
        val converter = converterFor(displayCurrency ?: Currency.RSD, rows)
        return rows.toMonthlyResponse(MAX_EXPENSES, converter, displayCurrency)
    }

    /** A converter into [target], loaded with the rates needed for [rows]. */
    private fun converterFor(
        target: String,
        rows: List<ExpenseRow>,
    ): CurrencyConverter {
        val rateKeys = rows.map { it.rateKey() }
        val keys = CurrencyConverter.keysFor(target, rateKeys)
        return CurrencyConverter(target, fxRates.rsdPerUnit(keys))
    }

    /** "2026-11" -> [2026-11-01T00:00, 2026-12-01T00:00) in the receipts' own wall-clock time. */
    private fun monthPeriod(month: String): Period {
        val yearMonth =
            try {
                YearMonth.parse(month)
            } catch (_: DateTimeParseException) {
                throw BadRequestException("The month must be in YYYY-MM format.", "INVALID_MONTH")
            }
        return Period(yearMonth.atDay(1).atStartOfDay(), yearMonth.plusMonths(1).atDay(1).atStartOfDay())
    }

    private companion object {
        const val MAX_EXPENSES = 2000
    }
}
