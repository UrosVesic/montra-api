package com.urosvesic.montra.api.expense.model

import java.time.OffsetDateTime

/** [from, to) */
data class Period(
    val from: OffsetDateTime,
    val to: OffsetDateTime,
)
