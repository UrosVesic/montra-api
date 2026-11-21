package com.urosvesic.montra.api.expense.service

import com.urosvesic.montra.api.currency.service.FxRateService
import com.urosvesic.montra.api.expense.model.Period
import com.urosvesic.montra.api.expense.repository.ExpenseRepository
import com.urosvesic.montra.api.profile.service.UserProfileService
import com.urosvesic.montra.api.signInAs
import com.urosvesic.montra.api.signOut
import com.urosvesic.montra.api.web.BadRequestException
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDateTime

class ExpenseServiceTest {
    private val period = slot<Period>()
    private val repository =
        mockk<ExpenseRepository> {
            every { findInPeriod(any(), capture(period), any()) } returns emptyList()
        }
    private val profiles = mockk<UserProfileService> { every { currency() } returns "RSD" }
    private val fxRates = mockk<FxRateService> { every { rsdPerUnit(any()) } returns emptyMap() }
    private val service = ExpenseService(repository, profiles, fxRates)

    private fun periodFor(month: String): Period {
        service.monthlyExpenses(month)
        return period.captured
    }

    @BeforeEach
    fun signIn() = signInAs("u")

    @AfterEach
    fun signOut() =
        com.urosvesic.montra.api
            .signOut()

    @Test
    fun `month bounds are wall-clock times, the same in every zone`() {
        val p = periodFor("2026-11")
        assertEquals(LocalDateTime.parse("2026-11-01T00:00"), p.from)
        assertEquals(LocalDateTime.parse("2026-12-01T00:00"), p.to)
    }

    @Test
    fun `rejects a malformed month`() {
        assertThrows<BadRequestException> { periodFor("11-2026") }
    }
}
