package com.urosvesic.montra.api.security

import jakarta.servlet.DispatcherType
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.HttpStatusEntryPoint
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter

@Configuration
class SecurityConfig {

    /** true only in the `local` profile (application-local.yml): trust the X-User-Id header. */
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        @Value("\${montra.security.local-user-header:false}") localUserHeader: Boolean,
    ): SecurityFilterChain =
        http
            .apply { if (localUserHeader) addFilterBefore(LocalUserHeaderFilter(), AbstractPreAuthenticatedProcessingFilter::class.java) }
            .csrf { it.disable() }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .logout { it.disable() }
            .requestCache { it.disable() }
            .sessionManagement { it.disable() }
            .addFilterBefore(ApiGatewayClaimsFilter(), AbstractPreAuthenticatedProcessingFilter::class.java)
            .authorizeHttpRequests {
                // error forwards (DispatcherType.ERROR) must render the real status, not a 401
                it.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                it.anyRequest().authenticated()
            }
            .exceptionHandling { it.authenticationEntryPoint(HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)) }
            .build()
}
