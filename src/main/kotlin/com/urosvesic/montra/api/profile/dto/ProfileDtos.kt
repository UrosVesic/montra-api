package com.urosvesic.montra.api.profile.dto

data class ProfileResponse(
    /** ISO 4217 code all totals are converted into; null = shown in their original currencies */
    val currency: String?,
    /** currencies the user can pick */
    val supportedCurrencies: List<String>,
)

data class UpdateProfileRequest(
    /** null switches conversion off */
    val currency: String?,
)
