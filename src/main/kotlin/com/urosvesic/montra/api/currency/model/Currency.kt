package com.urosvesic.montra.api.currency.model

/**
 * Currencies with an NBS middle rate (kurs.resenje.org), plus RSD. NBS quotes everything in
 * dinars, so RSD is the pivot: any A -> B is rsdPerUnit(A) / rsdPerUnit(B).
 * Must match the receipt processor's list.
 */
object Currency {
    const val RSD = "RSD"
    const val DEFAULT = RSD

    val SUPPORTED: Set<String> =
        setOf(
            "RSD",
            "EUR",
            "USD",
            "CHF",
            "GBP",
            "HUF",
            "BAM",
            "MKD",
            "RON",
            "CZK",
            "PLN",
            "DKK",
            "NOK",
            "SEK",
            "TRY",
            "RUB",
            "BYN",
            "AED",
            "AUD",
            "CAD",
            "CNY",
            "INR",
            "JPY",
            "KWD",
        )

    fun isSupported(code: String): Boolean = code in SUPPORTED
}
