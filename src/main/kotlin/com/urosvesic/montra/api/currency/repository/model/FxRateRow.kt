package com.urosvesic.montra.api.currency.repository.model

import com.urosvesic.montra.api.currency.model.RateKey
import java.math.BigDecimal

/** A `montra.fx_rates` row: dinars per one unit of [key]'s currency on [key]'s date. */
data class FxRateRow(
    val key: RateKey,
    val rsdPerUnit: BigDecimal,
)
