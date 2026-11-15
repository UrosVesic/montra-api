package com.urosvesic.montra.api.currency.model

import java.time.LocalDate

/** The NBS rate of [currency] valid on [date]. */
data class RateKey(
    val currency: String,
    val date: LocalDate,
)
