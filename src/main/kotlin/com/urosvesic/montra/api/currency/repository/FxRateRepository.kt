package com.urosvesic.montra.api.currency.repository

import com.urosvesic.montra.api.currency.model.RateKey
import com.urosvesic.montra.api.currency.repository.model.FxRateRow
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.Date
import java.time.LocalDate

/** Cache of NBS rates (`montra.fx_rates`); a stored rate never changes. */
@Repository
class FxRateRepository(
    private val jdbc: JdbcClient,
) {
    /** Every stored rate whose currency is in [currencies] and date in [dates] (the cross product, not exact pairs). */
    fun findRates(
        currencies: Collection<String>,
        dates: Collection<LocalDate>,
    ): List<FxRateRow> =
        jdbc
            .sql(
                """
                select currency, rate_date, rsd_per_unit from montra.fx_rates
                where currency = any(:currencies) and rate_date = any(:dates)
                """.trimIndent(),
            ).param("currencies", currencies.toTypedArray())
            .param("dates", dates.map(Date::valueOf).toTypedArray())
            .query { rs, _ ->
                FxRateRow(
                    RateKey(rs.getString("currency"), rs.getObject("rate_date", LocalDate::class.java)),
                    rs.getBigDecimal("rsd_per_unit"),
                )
            }.list()

    fun insert(rates: List<FxRateRow>) {
        rates.forEach { (key, rate) ->
            jdbc
                .sql(
                    """
                    insert into montra.fx_rates (currency, rate_date, rsd_per_unit)
                    values (:currency, :date, :rate)
                    on conflict do nothing
                    """.trimIndent(),
                ).param("currency", key.currency)
                .param("date", key.date)
                .param("rate", rate)
                .update()
        }
    }
}
