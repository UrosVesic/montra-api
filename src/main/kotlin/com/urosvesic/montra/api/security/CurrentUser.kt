package com.urosvesic.montra.api.security

/** The signed-in Cognito user, from the JWT claims API Gateway already validated. */
data class CurrentUser(val userId: String, val email: String?)
