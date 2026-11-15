package com.urosvesic.montra.api.profile.repository

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
class UserProfileRepository(
    private val jdbc: JdbcClient,
) {
    /** null when the user never saved a profile or chose original currencies */
    fun findCurrency(userId: String): String? =
        jdbc
            .sql("select currency from montra.user_profiles where user_id = :userId")
            .param("userId", userId)
            .query(String::class.java)
            .optional()
            .orElse(null)

    fun upsertCurrency(
        userId: String,
        currency: String?,
    ) {
        jdbc
            .sql(
                """
                insert into montra.user_profiles (user_id, currency) values (:userId, :currency)
                on conflict (user_id) do update set currency = excluded.currency, updated_at = now()
                """.trimIndent(),
            ).param("userId", userId)
            .param("currency", currency)
            .update()
    }
}
