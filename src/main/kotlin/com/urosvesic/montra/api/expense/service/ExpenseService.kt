package com.urosvesic.montra.api.expense.service

import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.mapper.toMonthlyResponse
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.expense.repository.ExpenseRepository
import com.urosvesic.montra.api.security.currentUserId
import org.springframework.stereotype.Service
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

@Service
class ExpenseService(
    private val expenseRepository: ExpenseRepository,
) {
    /** The month's receipts for the dashboard, newest first, capped at [MAX_EXPENSES]. */
    fun monthlyExpenses(
        month: String,
        tz: String?,
    ): MonthlyExpensesResponse =
        expenseRepository
            .findInPeriod(currentUserId(), monthPeriod(month, tz), MAX_EXPENSES + 1)
            .toMonthlyResponse(MAX_EXPENSES)

    /** "2026-11" -> [2026-11-01T00:00, 2026-12-01T00:00) in the user's time zone (UTC if none given). */
    private fun monthPeriod(
        month: String,
        tz: String?,
    ): Period {
        val zone = parseZone(tz)
        val yearMonth =
            try {
                YearMonth.parse(month)
            } catch (_: DateTimeParseException) {
                throw IllegalArgumentException("month must be YYYY-MM")
            }
        val from = yearMonth.atDay(1).atStartOfDay(zone).toOffsetDateTime()
        val to =
            yearMonth
                .plusMonths(1)
                .atDay(1)
                .atStartOfDay(zone)
                .toOffsetDateTime()
        return Period(from, to)
    }

    /** Region ids only (no fixed offsets), so daylight saving is applied correctly. */
    private fun parseZone(tz: String?): ZoneId {
        if (tz.isNullOrBlank()) return ZoneOffset.UTC
        require(tz in ZoneId.getAvailableZoneIds()) { "tz must be an IANA zone id, e.g. Europe/Berlin" }
        return ZoneId.of(tz)
    }

    private companion object {
        const val MAX_EXPENSES = 2000
    }
}
