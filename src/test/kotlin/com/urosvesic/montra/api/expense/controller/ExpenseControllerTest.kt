package com.urosvesic.montra.api.expense.controller

import com.urosvesic.montra.api.expense.dto.ExpenseResponse
import com.urosvesic.montra.api.expense.dto.MonthlyExpensesResponse
import com.urosvesic.montra.api.expense.service.ExpenseService
import com.urosvesic.montra.api.security.SecurityConfig
import com.urosvesic.montra.api.security.asUser
import com.urosvesic.montra.api.web.ApiExceptionHandler
import com.urosvesic.montra.api.web.BadRequestException
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

@WebMvcTest(ExpenseController::class)
@Import(SecurityConfig::class, ApiExceptionHandler::class, ExpenseControllerTest.Mocks::class)
class ExpenseControllerTest {
    @TestConfiguration
    class Mocks {
        @Bean
        fun expenseService(): ExpenseService = mockk()
    }

    @Autowired
    lateinit var mvc: MockMvc

    @Autowired
    lateinit var expenses: ExpenseService

    @Test
    fun `month's expenses for the current user`() {
        every { expenses.monthlyExpenses("2026-11") } returns
            MonthlyExpensesResponse(
                "RSD",
                listOf(
                    ExpenseResponse(
                        UUID.fromString("00000000-0000-0000-0000-000000000001"),
                        OffsetDateTime.parse("2026-11-03T18:22:00+01:00"),
                        LocalDateTime.parse("2026-11-03T18:22:00"),
                        "Maxi",
                        "GROCERIES",
                        "Groceries",
                        BigDecimal("-149.40"),
                        "RSD",
                        BigDecimal("-149.40"),
                        "RSD",
                        true,
                        "NEEDS_REVIEW",
                        true,
                    ),
                ),
                truncated = false,
            )

        mvc
            .perform(get("/expenses").param("month", "2026-11").param("tz", "Europe/Berlin").asUser("user-a"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.truncated").value(false))
            .andExpect(jsonPath("$.expenses[0].merchant").value("Maxi"))
            .andExpect(jsonPath("$.expenses[0].purchasedLocal").value("2026-11-03T18:22:00"))
            .andExpect(jsonPath("$.expenses[0].categoryLabel").value("Groceries"))
            .andExpect(jsonPath("$.expenses[0].amount").value(-149.40))
            .andExpect(jsonPath("$.expenses[0].currency").value("RSD"))
            .andExpect(jsonPath("$.expenses[0].status").value("NEEDS_REVIEW"))
            .andExpect(jsonPath("$.expenses[0].hasPhoto").value(true))
    }

    @Test
    fun `invalid month is a bad request`() {
        every { expenses.monthlyExpenses("11-2026") } throws
            BadRequestException("The month must be in YYYY-MM format.", "INVALID_MONTH")

        mvc
            .perform(get("/expenses").param("month", "11-2026").asUser("user-a"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_MONTH"))
            .andExpect(jsonPath("$.detail").value("The month must be in YYYY-MM format."))
    }

    @Test
    fun `unexpected errors hide their message`() {
        every { expenses.monthlyExpenses("2026-11") } throws IllegalStateException("db password wrong")

        mvc
            .perform(get("/expenses").param("month", "2026-11").asUser("user-a"))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.code").value("INTERNAL"))
            .andExpect(jsonPath("$.detail").value("Something went wrong on our side. Please try again."))
    }

    @Test
    fun `old grouped endpoints are gone`() {
        mvc
            .perform(get("/expenses/category").param("month", "2026-11").asUser("user-a"))
            .andExpect(status().isNotFound)
    }
}
