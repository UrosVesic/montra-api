package com.urosvesic.montra.api.security

import com.amazonaws.serverless.proxy.RequestReader
import com.amazonaws.serverless.proxy.model.HttpApiV2AuthorizerMap
import com.amazonaws.serverless.proxy.model.HttpApiV2JwtAuthorizer
import com.amazonaws.serverless.proxy.model.HttpApiV2ProxyRequestContext
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder

/** Simulates what aws-serverless-java-container puts on the request after the JWT authorizer. */
fun MockHttpServletRequestBuilder.asUser(sub: String): MockHttpServletRequestBuilder {
    val context =
        HttpApiV2ProxyRequestContext().apply {
            authorizer =
                HttpApiV2AuthorizerMap().apply {
                    putJwtAuthorizer(HttpApiV2JwtAuthorizer().apply { claims = mapOf("sub" to sub, "email" to "$sub@example.com") })
                }
        }
    return requestAttr(RequestReader.HTTP_API_CONTEXT_PROPERTY, context)
}
