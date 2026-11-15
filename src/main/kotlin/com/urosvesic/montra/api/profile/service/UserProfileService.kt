package com.urosvesic.montra.api.profile.service

import com.urosvesic.montra.api.currency.model.Currency
import com.urosvesic.montra.api.profile.dto.ProfileResponse
import com.urosvesic.montra.api.profile.repository.UserProfileRepository
import com.urosvesic.montra.api.security.currentUserId
import org.springframework.stereotype.Service

@Service
class UserProfileService(
    private val repository: UserProfileRepository,
) {
    /** The currency totals are converted into; null (also before the user picks one) = original currencies. */
    fun currency(): String? = repository.findCurrency(currentUserId())

    fun profile(): ProfileResponse = ProfileResponse(currency(), Currency.SUPPORTED.toList())

    fun updateCurrency(currency: String?): ProfileResponse {
        val code = currency?.trim()?.uppercase()?.ifEmpty { null }
        require(code == null || Currency.isSupported(code)) { "Unsupported currency: $currency" }
        repository.upsertCurrency(currentUserId(), code)
        return ProfileResponse(code, Currency.SUPPORTED.toList())
    }
}
