package com.urosvesic.montra.api.currency.client.model

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal

/**
 * kurs.resenje.org rate: dinars for [parity] units (e.g. 100 JPY). On weekends/holidays
 * `date_from` is the last business day whose rate is still valid.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class NbsRateDTO(
    val code: String,
    val parity: BigDecimal,
    @JsonProperty("exchange_middle") val exchangeMiddle: BigDecimal,
)
