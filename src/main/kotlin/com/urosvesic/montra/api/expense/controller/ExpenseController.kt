package com.urosvesic.montra.api.expense.controller

import com.urosvesic.montra.api.expense.dto.GroupedExpensesResponse
import com.urosvesic.montra.api.expense.dto.ReceiptsByGroupResponse
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import com.urosvesic.montra.api.expense.service.ExpenseService
import com.urosvesic.montra.api.security.CurrentUser
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Monthly spending, grouped by category or merchant.
 * `tz` (IANA zone id, e.g. America/New_York) decides where the month starts and ends; defaults to UTC.
 * The group is a query parameter, not a path segment: names contain spaces, non-ASCII letters and
 * slashes, and API Gateway hands the Lambda a decoded path, which Spring Security's firewall rejects.
 */
@RestController
@RequestMapping("/expenses")
class ExpenseController(private val expenses: ExpenseService) {

    @GetMapping("/category")
    fun byCategory(@AuthenticationPrincipal user: CurrentUser, @RequestParam month: String, @RequestParam(required = false) tz: String?): List<GroupedExpensesResponse> =
        expenses.totalsByGroup(user.userId, ExpenseGrouping.CATEGORY, month, tz)

    @GetMapping("/merchant")
    fun byMerchant(@AuthenticationPrincipal user: CurrentUser, @RequestParam month: String, @RequestParam(required = false) tz: String?): List<GroupedExpensesResponse> =
        expenses.totalsByGroup(user.userId, ExpenseGrouping.MERCHANT, month, tz)

    @GetMapping("/category/receipts")
    fun receiptsInCategory(
        @AuthenticationPrincipal user: CurrentUser,
        @RequestParam("name") category: String,
        @RequestParam month: String,
        @RequestParam(required = false) tz: String?,
    ): ReceiptsByGroupResponse = expenses.receiptsInGroup(user.userId, ExpenseGrouping.CATEGORY, category, month, tz)

    @GetMapping("/merchant/receipts")
    fun receiptsOfMerchant(
        @AuthenticationPrincipal user: CurrentUser,
        @RequestParam("name") merchant: String,
        @RequestParam month: String,
        @RequestParam(required = false) tz: String?,
    ): ReceiptsByGroupResponse = expenses.receiptsInGroup(user.userId, ExpenseGrouping.MERCHANT, merchant, month, tz)
}
