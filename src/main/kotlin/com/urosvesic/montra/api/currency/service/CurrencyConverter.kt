package com.urosvesic.montra.api.currency.service

import com.urosvesic.montra.api.currency.model.RateKey
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Converts amounts into [target] with rates from [FxRateService.rsdPerUnit]
 * ([rates] must contain the target's rate for each date too).
 */
class CurrencyConverter(
    val target: String,
    private val rates: Map<RateKey, BigDecimal>,
) {
    /** null when a rate is missing (NBS unavailable). */
    fun convert(
        amount: BigDecimal,
        from: String,
        date: LocalDate,
    ): BigDecimal? {
        if (from == target) return amount
        val fromRate = rates[RateKey(from, date)] ?: return null
        val toRate = rates[RateKey(target, date)] ?: return null
        return amount
            .multiply(fromRate)
            .divide(toRate, MathContext.DECIMAL64)
            .setScale(2, RoundingMode.HALF_EVEN)
    }

    companion object {
        /** The rate keys needed to convert amounts in these (currency, date) pairs into [target]. */
        fun keysFor(
            target: String,
            rateKeys: Collection<RateKey>,
        ): Set<RateKey> =
            rateKeys
                .filter { it.currency != target }
                .flatMap { listOf(it, RateKey(target, it.date)) }
                .toSet()
    }
}
