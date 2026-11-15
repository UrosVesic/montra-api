package com.urosvesic.montra.api.currency.client

import com.urosvesic.montra.api.currency.client.model.NbsRateDTO
import com.urosvesic.montra.api.currency.config.NbsClientConfig
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate

/** NBS official middle rates via kurs.resenje.org (free, no key). */
@Component
@RegisterReflectionForBinding(NbsRateDTO::class)
class NbsRateClient(
    @Qualifier(NbsClientConfig.NBS_REST_CLIENT_BEAN_NAME)
    private val restClient: RestClient,
) {
    /** Dinars per 1 unit of [currency] valid on [date] (the last business day's rate on weekends). */
    fun rsdPerUnit(
        currency: String,
        date: LocalDate,
    ): BigDecimal {
        val rate =
            restClient
                .get()
                .uri("/currencies/{code}/rates/{date}", currency.lowercase(), date)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body<NbsRateDTO>()!!
        return rate.exchangeMiddle.divide(rate.parity, MathContext.DECIMAL64)
    }
}
