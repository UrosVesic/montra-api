package com.urosvesic.montra.api.expense.service

import com.urosvesic.montra.api.currency.service.FxRateService
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.expense.repository.ExpenseRepository
import com.urosvesic.montra.api.profile.service.UserProfileService
import com.urosvesic.montra.api.signInAs
import com.urosvesic.montra.api.signOut
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.OffsetDateTime

class ExpenseServiceTest {
    private val period = slot<Period>()
    private val repository =
        mockk<ExpenseRepository> {
            every { findInPeriod(any(), capture(period), any()) } returns emptyList()
        }
    private val profiles = mockk<UserProfileService> { every { currency() } returns "RSD" }
    private val fxRates = mockk<FxRateService> { every { rsdPerUnit(any()) } returns emptyMap() }
    private val service = ExpenseService(repository, profiles, fxRates)

    private fun periodFor(tz: String?): Period {
        service.monthlyExpenses("2026-11", tz)
        return period.captured
    }

    @BeforeEach
    fun signIn() = signInAs("u")

    @AfterEach
    fun signOut() =
        com.urosvesic.montra.api
            .signOut()

    @Test
    fun `defaults to UTC`() {
        val p = periodFor(null)
        assertEquals(OffsetDateTime.parse("2026-11-01T00:00:00Z").toInstant(), p.from.toInstant())
        assertEquals(OffsetDateTime.parse("2026-12-01T00:00:00Z").toInstant(), p.to.toInstant())
    }

    @Test
    fun `month boundaries follow the given zone`() {
        val ny = periodFor("America/New_York")
        // November 1st is still EDT (-04:00), December 1st is EST (-05:00)
        assertEquals(OffsetDateTime.parse("2026-11-01T00:00:00-04:00").toInstant(), ny.from.toInstant())
        assertEquals(OffsetDateTime.parse("2026-12-01T00:00:00-05:00").toInstant(), ny.to.toInstant())

        val berlin = periodFor("Europe/Berlin")
        assertEquals(OffsetDateTime.parse("2026-11-01T00:00:00+01:00").toInstant(), berlin.from.toInstant())
    }

    @Test
    fun `rejects unknown zones and fixed offsets`() {
        assertThrows<IllegalArgumentException> { periodFor("Mars/Olympus") }
        assertThrows<IllegalArgumentException> { periodFor("+01:00") }
    }
}
