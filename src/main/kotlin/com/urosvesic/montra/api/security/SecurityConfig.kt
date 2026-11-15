package com.urosvesic.montra.api.security

import jakarta.servlet.DispatcherType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.HttpStatusEntryPoint
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter

// replaced by LocalSecurityConfig (src/test) in the `local` profile: two any-request chains are rejected
@Configuration
@Profile("!local")
class SecurityConfig {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain =
        http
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
            }.exceptionHandling { it.authenticationEntryPoint(HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)) }
            .build()
}
