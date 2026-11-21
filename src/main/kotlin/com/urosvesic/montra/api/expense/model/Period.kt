package com.urosvesic.montra.api.expense.model

import java.time.LocalDateTime

/** [from, to) in wall-clock purchase time, the same anywhere on the planet */
data class Period(
    val from: LocalDateTime,
    val to: LocalDateTime,
)
