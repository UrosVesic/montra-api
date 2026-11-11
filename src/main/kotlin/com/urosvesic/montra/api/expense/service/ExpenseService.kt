package com.urosvesic.montra.api.expense.service

import com.urosvesic.montra.api.expense.model.ExpenseGroupTotal
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.expense.model.ReceiptsInGroup
import com.urosvesic.montra.api.expense.repository.ExpenseRepository
import com.urosvesic.montra.api.receipt.service.ReceiptService
import java.math.BigDecimal
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import org.springframework.stereotype.Service

@Service
class ExpenseService(
    private val expenses: ExpenseRepository,
    private val receipts: ReceiptService,
) {

    fun totalsByGroup(userId: String, grouping: ExpenseGrouping, month: String, tz: String?): List<ExpenseGroupTotal> =
        expenses.totalsByGroup(userId, grouping, monthPeriod(month, tz))

    fun receiptsInGroup(userId: String, grouping: ExpenseGrouping, group: String, month: String, tz: String?): ReceiptsInGroup {
        val ids = expenses.findReceiptIds(userId, grouping, group, monthPeriod(month, tz))
        val found = receipts.findWithItems(userId, ids)
        val total = found.fold(BigDecimal.ZERO) { sum, r ->
            if (r.transactionType == "REFUND") sum - r.totalAmount else sum + r.totalAmount
        }
        return ReceiptsInGroup(found, total)
    }

    /** "2026-11" -> [2026-11-01T00:00, 2026-12-01T00:00) in the user's time zone (UTC if none given). */
    private fun monthPeriod(month: String, tz: String?): Period {
        val zone = parseZone(tz)
        val yearMonth = try {
            YearMonth.parse(month)
        } catch (_: DateTimeParseException) {
            throw IllegalArgumentException("month must be YYYY-MM")
        }
        val from = yearMonth.atDay(1).atStartOfDay(zone).toOffsetDateTime()
        val to = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toOffsetDateTime()
        return Period(from, to)
    }

    /** Region ids only (no fixed offsets), so daylight saving is applied correctly. */
    private fun parseZone(tz: String?): ZoneId {
        if (tz.isNullOrBlank()) return ZoneOffset.UTC
        require(tz in ZoneId.getAvailableZoneIds()) { "tz must be an IANA zone id, e.g. Europe/Berlin" }
        return ZoneId.of(tz)
    }
}
