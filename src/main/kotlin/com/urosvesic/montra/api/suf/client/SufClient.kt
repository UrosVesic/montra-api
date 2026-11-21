package com.urosvesic.montra.api.suf.client

import com.urosvesic.montra.api.suf.client.model.SufItem
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import com.urosvesic.montra.api.suf.client.model.SufSpecificationsDTO
import com.urosvesic.montra.api.suf.client.model.SufVerificationUrl
import com.urosvesic.montra.api.suf.config.SufClientConfig
import org.slf4j.LoggerFactory
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.body
import java.net.URI

@Component
@RegisterReflectionForBinding(SufReceiptDTO::class, SufSpecificationsDTO::class)
class SufClient(
    @Qualifier(SufClientConfig.SUF_REST_CLIENT_BEAN_NAME)
    private val restClient: RestClient,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    companion object {
        private val SPECIFICATIONS_URI = URI.create("https://${SufVerificationUrl.HOST}/specifications")
        private val TOKEN_REGEX = Regex("""viewModel\.Token\('([^']*)'\)""")
        const val REJECTED_MESSAGE =
            "The tax authority (SUF) did not recognize this receipt. Rescan the QR code; " +
                "if it still fails, the receipt may not be registered yet, so try again later."
        const val UNAVAILABLE_MESSAGE =
            "The tax authority (SUF) service is not responding right now. Please try again in a few minutes."
        private val INVOICE_NUMBER_REGEX = Regex("""viewModel\.InvoiceNumber\('([^']*)'\)""")
    }

    fun getReceiptDetails(verificationUrl: SufVerificationUrl) =
        sufCall("receipt details", verificationUrl) {
            restClient
                .get()
                .uri(verificationUrl.uri)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body<SufReceiptDTO>()!!
        }

    fun getTokenAndInvoiceNumber(verificationUrl: SufVerificationUrl): Pair<String, String> =
        sufCall("verification page", verificationUrl) {
            val html = getVerificationPage(verificationUrl)
            val token = html.extract(TOKEN_REGEX, "specifications token")
            val invoiceNumber = html.extract(INVOICE_NUMBER_REGEX, "invoice number")
            token to invoiceNumber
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
            sufCall("specifications", null) {
                restClient
                    .post()
                    .uri(SPECIFICATIONS_URI)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body<SufSpecificationsDTO>()!!
            }
        if (!response.success) {
            log.warn("SUF /specifications returned success=false for invoice {}", invoiceNumber)
            throw SufException(UNAVAILABLE_MESSAGE, rejected = false)
        }
        return response.items
    }

    private fun getVerificationPage(verificationUrl: SufVerificationUrl): String =
        restClient
            .get()
            .uri(verificationUrl.uri)
            .accept(MediaType.TEXT_HTML)
            .retrieve()
            .body<String>()!!

    /**
     * Turns every failure of a SUF call into a [SufException] with a message the user can act on,
     * and logs what failed (host, status, start of `vl`) so the bad link can be identified.
     */
    private fun <T> sufCall(
        what: String,
        verificationUrl: SufVerificationUrl?,
        block: () -> T,
    ): T =
        try {
            block()
        } catch (e: SufException) {
            throw e
        } catch (e: HttpClientErrorException) {
            log.warn("SUF {} rejected: status={} link={}", what, e.statusCode.value(), verificationUrl.describe())
            throw SufException(REJECTED_MESSAGE, rejected = true, e.statusCode.value(), e)
        } catch (e: RestClientResponseException) {
            log.warn("SUF {} failed: status={} link={}", what, e.statusCode.value(), verificationUrl.describe())
            throw SufException(UNAVAILABLE_MESSAGE, rejected = false, e.statusCode.value(), e)
        } catch (e: RestClientException) {
            log.warn("SUF {} failed: {} link={}", what, e.message, verificationUrl.describe())
            throw SufException(UNAVAILABLE_MESSAGE, rejected = false, cause = e)
        } catch (e: IllegalStateException) {
            log.warn("SUF {} unreadable: {} link={}", what, e.message, verificationUrl.describe())
            throw SufException(REJECTED_MESSAGE, rejected = true, cause = e)
        }

    private fun SufVerificationUrl?.describe(): String = this?.uri?.let { "${it.host}${it.rawPath}?${it.rawQuery?.take(24)}…" } ?: "-"

    private fun String.extract(
        regex: Regex,
        what: String,
    ): String =
        regex.find(this)?.groupValues?.get(1)
            ?: throw IllegalStateException("SUF verification page has no $what")
}
