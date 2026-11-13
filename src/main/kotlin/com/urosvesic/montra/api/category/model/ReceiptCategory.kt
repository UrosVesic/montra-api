package com.urosvesic.montra.api.category.model

/**
 * Spending category of a whole receipt. The description is what Jev reads for each option;
 * receipts can come from any country and be in any language, so descriptions name kinds of
 * shops and goods rather than specific local chains.
 */

/** [label] is the display name sent to the frontend. */
enum class ReceiptCategory(
    val label: String,
    val description: String,
) {
    GROCERIES("Groceries", "Supermarkets, grocery stores, bakeries, butchers, food markets"),
    RESTAURANTS_FOOD_DELIVERY("Restaurants & delivery", "Restaurants, cafes, bars, fast food, food delivery apps"),
    FUEL_TRANSPORT(
        "Fuel & transport",
        "Fuel and charging stations, parking, tolls, taxi and ride hailing, public transport, flights, car service",
    ),
    HOUSEHOLD("Household", "Home and garden, furniture, cleaning supplies, hardware and DIY stores"),
    HEALTH_PHARMACY("Health & pharmacy", "Pharmacies, medicines, doctors, labs, dentists, opticians"),
    PERSONAL_CARE("Personal care", "Drugstores, cosmetics, hairdressers, beauty salons"),
    CLOTHING("Clothing", "Clothes, shoes, accessories"),
    ELECTRONICS("Electronics", "Electronics, phones, computers, appliances, gaming"),
    UTILITIES_BILLS("Utilities & bills", "Electricity, water, heating, internet, mobile, TV and other recurring bills"),
    ENTERTAINMENT("Entertainment", "Cinema, concerts, events, sports, hobbies, books, travel and accommodation, subscriptions"),
    ALCOHOL_TOBACCO("Alcohol & tobacco", "Kiosks, liquor and tobacco shops, purchases of mainly cigarettes or alcohol"),
    OTHER("Other", "Anything that does not clearly fit another category"),
}

/** Display name of a stored category value; UNCATEGORIZED (grouping bucket) and unknown values pass through readable. */
fun categoryLabel(value: String?): String? =
    when (value) {
        null -> null
        "UNCATEGORIZED" -> "Uncategorized"
        else -> ReceiptCategory.entries.firstOrNull { it.name == value }?.label ?: value
    }
