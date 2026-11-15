package com.urosvesic.montra.api.currency.service

import com.urosvesic.montra.api.currency.client.NbsRateClient
import com.urosvesic.montra.api.currency.model.Currency
import com.urosvesic.montra.api.currency.model.RateKey
import com.urosvesic.montra.api.currency.repository.FxRateRepository
import com.urosvesic.montra.api.currency.repository.model.FxRateRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.util.concurrent.Executors

/**
 * NBS middle rates (dinars per unit), read from `montra.fx_rates` and fetched from NBS on a miss.
 * RSD is the pivot: A -> B = amount * rsdPerUnit(A) / rsdPerUnit(B), so any pair works,
 * e.g. HUF -> EUR. Rates that NBS can't deliver are left out of the result; the caller decides.
 */
@Service
class FxRateService(
    private val repository: FxRateRepository,
    private val client: NbsRateClient,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Dinars per unit for each key; RSD is always 1. Missing keys = NBS unavailable. */
    fun rsdPerUnit(keys: Set<RateKey>): Map<RateKey, BigDecimal> {
        val (rsd, foreign) = keys.partition { it.currency == Currency.RSD }

        val cached = cachedRates(foreign)
        val cachedKeys = cached.map { it.key }.toSet()

        val keysToFetch = foreign.filterNot(cachedKeys::contains)
        val fetched = fetch(keysToFetch)
        repository.insert(fetched)

        val pivot = rsd.map { FxRateRow(it, BigDecimal.ONE) }
        return (pivot + cached + fetched).associate { it.key to it.rsdPerUnit }
    }

    /** The repository matches currency x date, a superset of [keys]; keep only the requested pairs. */
    private fun cachedRates(keys: List<RateKey>): List<FxRateRow> {
        if (keys.isEmpty()) return emptyList()
        val currencies = keys.map { it.currency }.distinct()
        val dates = keys.map { it.date }.distinct()
        val wanted = keys.toSet()
        return repository.findRates(currencies, dates).filter { it.key in wanted }
    }

    /** Fetched concurrently (one HTTP call each), so a month of uncached dates stays fast. */
    private fun fetch(keys: List<RateKey>): List<FxRateRow> {
        if (keys.isEmpty()) return emptyList()
        return Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            keys
                .map { key -> key to executor.submit<BigDecimal> { client.rsdPerUnit(key.currency, key.date) } }
                .mapNotNull { (key, future) ->
                    runCatching { FxRateRow(key, future.get()) }
                        .onFailure { log.warn("NBS rate {} on {} unavailable: {}", key.currency, key.date, it.message) }
                        .getOrNull()
                }
        }
    }
}
