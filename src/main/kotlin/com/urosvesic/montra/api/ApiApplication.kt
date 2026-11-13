package com.urosvesic.montra.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration

/**
 * On Lambda (custom runtime, native binary) aws-serverless-java-container starts its own
 * event loop that polls the Lambda Runtime API and dispatches each API Gateway event to MVC.
 */
// no in-memory user: authentication comes only from the API Gateway JWT claims
@SpringBootApplication(exclude = [UserDetailsServiceAutoConfiguration::class])
@ConfigurationPropertiesScan
class ApiApplication

fun main(args: Array<String>) {
    runApplication<ApiApplication>(*args)
}
