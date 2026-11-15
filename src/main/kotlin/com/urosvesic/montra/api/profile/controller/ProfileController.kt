package com.urosvesic.montra.api.profile.controller

import com.urosvesic.montra.api.profile.dto.ProfileResponse
import com.urosvesic.montra.api.profile.dto.UpdateProfileRequest
import com.urosvesic.montra.api.profile.service.UserProfileService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** The signed-in user's settings; for now only the display currency. */
@RestController
@RequestMapping("/profile")
class ProfileController(
    private val profiles: UserProfileService,
) {
    @GetMapping
    fun get(): ProfileResponse = profiles.profile()

    @PutMapping
    fun update(
        @Valid @RequestBody request: UpdateProfileRequest,
    ): ProfileResponse = profiles.updateCurrency(request.currency)
}
