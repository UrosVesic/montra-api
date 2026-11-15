package com.urosvesic.montra.api.currency.service

import com.urosvesic.montra.api.currency.client.NbsRateClient
import com.urosvesic.montra.api.currency.model.RateKey
import com.urosvesic.montra.api.currency.repository.FxRateRepository
import com.urosvesic.montra.api.currency.repository.model.FxRateRow
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class FxRateServiceTest {
    private val day = LocalDate.parse("2026-11-14")
    private val eur = RateKey("EUR", day)
    private val huf = RateKey("HUF", day)
    private val repository = mockk<FxRateRepository>()
    private val client = mockk<NbsRateClient>()
    private val service = FxRateService(repository, client)

    @Test
    fun `RSD is 1, cached rates skip NBS, missing ones are fetched and stored`() {
        every { repository.findRates(listOf("EUR", "HUF"), listOf(day)) } returns listOf(FxRateRow(eur, BigDecimal("117.62")))
        every { client.rsdPerUnit("HUF", day) } returns BigDecimal("0.298")
        justRun { repository.insert(listOf(FxRateRow(huf, BigDecimal("0.298")))) }

        val rates = service.rsdPerUnit(setOf(RateKey("RSD", day), eur, huf))

        assertEquals(BigDecimal.ONE, rates[RateKey("RSD", day)])
        assertEquals(BigDecimal("117.62"), rates[eur])
        assertEquals(BigDecimal("0.298"), rates[huf])
        verify(exactly = 0) { client.rsdPerUnit("EUR", any()) }
        verify { repository.insert(listOf(FxRateRow(huf, BigDecimal("0.298")))) }
    }

    @Test
    fun `an NBS failure leaves the rate out instead of failing`() {
        every { repository.findRates(listOf("EUR"), listOf(day)) } returns emptyList()
        every { client.rsdPerUnit("EUR", day) } throws IllegalStateException("down")
        justRun { repository.insert(emptyList()) }

        assertEquals(emptyMap<RateKey, BigDecimal>(), service.rsdPerUnit(setOf(eur)))
    }
}
