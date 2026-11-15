package com.urosvesic.montra.api.currency.config

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

/** JDK HttpClient, like the SUF client: no extra dependency in the native image. */
@Configuration
class NbsClientConfig(
    private val restClientBuilder: RestClient.Builder,
) {
    companion object {
        const val NBS_REST_CLIENT_BEAN_NAME = "nbsRestClient"
    }

    @Bean
    @Qualifier(NBS_REST_CLIENT_BEAN_NAME)
    fun nbsRestClient(): RestClient {
        val httpClient =
            HttpClient
                .newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build()
        val requestFactory =
            JdkClientHttpRequestFactory(httpClient).apply {
                setReadTimeout(Duration.ofSeconds(3))
            }
        return restClientBuilder
            .clone()
            .baseUrl("https://kurs.resenje.org/api/v1")
            .requestFactory(requestFactory)
            .build()
    }
}
