package com.urosvesic.montra.api.security

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
import org.springframework.security.core.context.SecurityContextHolder

/** The signed-in Cognito user, from the JWT claims API Gateway already validated. */
data class CurrentUser(
    val userId: String,
    val email: String?,
)

/** The user of the current request; for services, so controllers don't have to pass it down. */
fun currentUser(): CurrentUser =
    SecurityContextHolder.getContext().authentication?.principal as? CurrentUser
        ?: throw AuthenticationCredentialsNotFoundException("No authenticated user")

fun currentUserId(): String = currentUser().userId
