package com.urosvesic.montra.api

import com.urosvesic.montra.api.security.CurrentUser
import org.springframework.security.authentication.TestingAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder

/** Signs [userId] in for the current thread, as the security filters do for a request. */
fun signInAs(userId: String) {
    SecurityContextHolder.getContext().authentication =
        TestingAuthenticationToken(CurrentUser(userId, email = null), "")
}

fun signOut() = SecurityContextHolder.clearContext()
