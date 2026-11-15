package com.urosvesic.montra.api.local

import com.urosvesic.montra.api.ApiApplication
import org.springframework.boot.runApplication

/**
 * Local development entry point (Tomcat on :8080, user from the X-User-Id header). Lives in src/test
 * so none of it ships to Lambda. Run with `./mvnw spring-boot:test-run`, or this main from the IDE.
 *
 * The `local` profile switches on the other classes in this package and application-local.yml.
 */
fun main(args: Array<String>) {
    runApplication<ApiApplication>(*args) { setAdditionalProfiles("local") }
}
