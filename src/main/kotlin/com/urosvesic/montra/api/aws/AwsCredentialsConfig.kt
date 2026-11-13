package com.urosvesic.montra.api.aws

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider
import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider

/**
 * On Lambda the role credentials are in env vars, so skip the default provider chain.
 * Spring Cloud AWS's CredentialsProviderAutoConfiguration backs off when this bean exists
 * (S3 client). The Parameter Store config import runs at bootstrap, before beans, and
 * still uses the default chain (env vars are checked early there anyway).
 * Local runs keep the default chain (~/.aws profile).
 */
@Configuration
@Profile("!local")
class AwsCredentialsConfig {

    @Bean
    fun awsCredentialsProvider(): AwsCredentialsProvider = EnvironmentVariableCredentialsProvider.create()
}
