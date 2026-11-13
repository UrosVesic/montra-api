package com.urosvesic.montra.api.suf.config

import com.urosvesic.montra.api.suf.config.properties.SufRequestProperties
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient

/**
 * JDK HttpClient instead of Apache: no extra dependency in the native image, and its pool
 * (30s default idle timeout) is enough for one request at a time per Lambda environment.
 */
@Configuration
@EnableConfigurationProperties(SufRequestProperties::class)
class SufClientConfig(
    private val restClientBuilder: RestClient.Builder,
    private val properties: SufRequestProperties,
) {
    companion object {
        const val SUF_REST_CLIENT_BEAN_NAME = "sufRestClient"
    }

    @Bean
    @Qualifier(SUF_REST_CLIENT_BEAN_NAME)
    fun sufRestClient(): RestClient {
        val httpClient =
            HttpClient
                .newBuilder()
                .connectTimeout(properties.connectTimeout)
                // must stay NEVER: SufVerificationUrl only allow-lists the first hop, a followed
                // redirect could lead anywhere
                .followRedirects(HttpClient.Redirect.NEVER)
                .build()
        val requestFactory =
            JdkClientHttpRequestFactory(httpClient).apply {
                setReadTimeout(properties.readTimeout)
            }
        return restClientBuilder
//            .baseUrl("https://suf.purs.gov.rs")
            .requestFactory(requestFactory)
            .build()
    }
}
