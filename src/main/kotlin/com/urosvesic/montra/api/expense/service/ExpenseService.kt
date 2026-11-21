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
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

@Service
class ExpenseService(
    private val expenseRepository: ExpenseRepository,
    private val profiles: UserProfileService,
    private val fxRates: FxRateService,
) {
    /** The month's receipts, amounts converted into the user's profile currency, for the dashboard, newest first, capped at [MAX_EXPENSES]. */
    fun monthlyExpenses(
        month: String,
        tz: String?,
    ): MonthlyExpensesResponse {
        val zone = parseZone(tz)
        val rows = expenseRepository.findInPeriod(currentUserId(), monthPeriod(month, zone), MAX_EXPENSES + 1)
        val displayCurrency = profiles.currency()
        // no display currency: still convert to RSD, only so the frontend can size chart slices
        val converter = converterFor(displayCurrency ?: Currency.RSD, rows, zone)
        return rows.toMonthlyResponse(MAX_EXPENSES, converter, zone, displayCurrency)
    }

    /** A converter into [target], loaded with the rates needed for [rows]. */
    private fun converterFor(
        target: String,
        rows: List<ExpenseRow>,
        zone: ZoneId,
    ): CurrencyConverter {
        val rateKeys = rows.map { it.rateKey(zone) }
        val keys = CurrencyConverter.keysFor(target, rateKeys)
        return CurrencyConverter(target, fxRates.rsdPerUnit(keys))
    }

    /** "2026-11" -> [2026-11-01T00:00, 2026-12-01T00:00) in the user's time zone (UTC if none given). */
    private fun monthPeriod(
        month: String,
        zone: ZoneId,
    ): Period {
        val yearMonth =
            try {
                YearMonth.parse(month)
            } catch (_: DateTimeParseException) {
                throw BadRequestException("The month must be in YYYY-MM format.", "INVALID_MONTH")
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
