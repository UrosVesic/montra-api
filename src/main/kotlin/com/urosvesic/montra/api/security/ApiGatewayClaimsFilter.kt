package com.urosvesic.montra.api.security

import com.amazonaws.serverless.proxy.RequestReader
import com.amazonaws.serverless.proxy.model.HttpApiV2ProxyRequestContext
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken
import org.springframework.web.filter.OncePerRequestFilter

/**
 * API Gateway's JWT authorizer has already validated the Cognito token; its claims arrive in
 * the HTTP API v2 request context. This filter turns `sub` into the authenticated principal.
 * Without claims (direct invoke, no authorizer) the request stays anonymous -> 401.
 */
class ApiGatewayClaimsFilter : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        val claims =
            (request.getAttribute(RequestReader.HTTP_API_CONTEXT_PROPERTY) as? HttpApiV2ProxyRequestContext)
                ?.authorizer
                ?.takeIf { it.isJwt }
                ?.jwtAuthorizer
                ?.claims
        val userId = claims?.get("sub")
        if (!userId.isNullOrBlank()) {
            val user = CurrentUser(userId, claims["email"])
            SecurityContextHolder.getContext().authentication =
                PreAuthenticatedAuthenticationToken(user, null, emptyList())
        }
        chain.doFilter(request, response)
    }
}
