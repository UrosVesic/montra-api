package com.urosvesic.montra.api.expense.model

import com.urosvesic.montra.api.category.model.categoryLabel

/**
 * How expenses are grouped. [sqlKey] is a fixed SQL expression (never user input);
 * receipts without a value fall into a named bucket so they still show up.
 */
enum class ExpenseGrouping(
    val sqlKey: String,
) {
    CATEGORY("coalesce(r.category, 'UNCATEGORIZED')"),
    MERCHANT("coalesce(r.business_name, 'UNKNOWN')"),
    ;

    /** Display name of a group key, for the frontend. */
    fun label(group: String): String =
        when (this) {
            CATEGORY -> categoryLabel(group) ?: group
            MERCHANT -> if (group == "UNKNOWN") "Unknown merchant" else group
        }
}
