package com.urosvesic.montra.api.local

import com.urosvesic.montra.api.security.CurrentUser
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Local development only (`local` profile, no API Gateway in front): the user comes from the
 * X-User-Id header, e.g. `curl -H 'X-User-Id: <cognito sub>' localhost:8080/expenses?month=2026-11`.
 */
class LocalUserHeaderFilter : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        val userId = request.getHeader(HEADER)
        if (!userId.isNullOrBlank() && SecurityContextHolder.getContext().authentication == null) {
            SecurityContextHolder.getContext().authentication =
                PreAuthenticatedAuthenticationToken(CurrentUser(userId, email = null), null, emptyList())
        }
        chain.doFilter(request, response)
    }

    private companion object {
        const val HEADER = "X-User-Id"
    }
}
