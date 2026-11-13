package com.urosvesic.montra.api.suf.client

import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import com.urosvesic.montra.api.suf.config.SufClientConfig
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.net.URI

@Component
class SufClient(
    @Qualifier(SufClientConfig.SUF_REST_CLIENT_BEAN_NAME)
    private val restClient: RestClient
) {

    fun getReceiptDetails(verificationUrl: String) =
        restClient.get()
            // URI, not String: a String is treated as a template and re-encoded, which corrupts
            // the already-encoded `vl` query param (SUF then answers 400)
            .uri(URI.create(verificationUrl))
            // SUF negotiates by Accept: without it, it returns the HTML verification page
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .body<SufReceiptDTO>()!!
}