package com.urosvesic.montra.api.suf.client

import com.urosvesic.montra.api.suf.client.model.SufItem
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import com.urosvesic.montra.api.suf.client.model.SufSpecificationsDTO
import com.urosvesic.montra.api.suf.client.model.SufVerificationUrl
import com.urosvesic.montra.api.suf.config.SufClientConfig
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.net.URI

@Component
@RegisterReflectionForBinding(SufReceiptDTO::class, SufSpecificationsDTO::class)
class SufClient(
    @Qualifier(SufClientConfig.SUF_REST_CLIENT_BEAN_NAME)
    private val restClient: RestClient,
) {
    companion object {
        private val SPECIFICATIONS_URI = URI.create("https://${SufVerificationUrl.HOST}/specifications")
        private val TOKEN_REGEX = Regex("""viewModel\.Token\('([^']*)'\)""")
        private val INVOICE_NUMBER_REGEX = Regex("""viewModel\.InvoiceNumber\('([^']*)'\)""")
    }

    fun getReceiptDetails(verificationUrl: SufVerificationUrl) =
        restClient
            .get()
            .uri(verificationUrl.uri)
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .body<SufReceiptDTO>()!!

    fun getTokenAndInvoiceNumber(verificationUrl: SufVerificationUrl): Pair<String, String> {
        val html = getVerificationPage(verificationUrl)
        val token = html.extract(TOKEN_REGEX, "specifications token")
        val invoiceNumber = html.extract(INVOICE_NUMBER_REGEX, "invoice number")
        return token to invoiceNumber
    }

    /**
     * Items need a token that only the HTML verification page carries, hence the extra GET.
     * The invoice number is read from the same page, so this doesn't depend on [getReceiptDetails]
     * and both can run concurrently.
     */
    fun getReceiptItems(
        invoiceNumber: String,
        token: String,
    ): List<SufItem> {
        val form =
            LinkedMultiValueMap<String, String>().apply {
                add("invoiceNumber", invoiceNumber)
                add("token", token)
            }
        val response =
            restClient
                .post()
                .uri(SPECIFICATIONS_URI)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body<SufSpecificationsDTO>()!!
        check(response.success) { "SUF /specifications failed for invoice $invoiceNumber" }
        return response.items
    }

    private fun getVerificationPage(verificationUrl: SufVerificationUrl): String =
        restClient
            .get()
            .uri(verificationUrl.uri)
            .accept(MediaType.TEXT_HTML)
            .retrieve()
            .body<String>()!!

    private fun String.extract(
        regex: Regex,
        what: String,
    ): String =
        regex.find(this)?.groupValues?.get(1)
            ?: throw IllegalStateException("SUF verification page has no $what")
}
