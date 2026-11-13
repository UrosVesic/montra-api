package com.urosvesic.montra.api.suf

import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import tools.jackson.module.kotlin.readValue
import java.math.BigDecimal
import java.time.Instant

class SufReceiptDTOTest {
    private val mapper = JsonMapper.builder().addModule(kotlinModule()).build()

    @Test
    fun `maps SUF verification response`() {
        val json = """
        {"invoiceRequest":{"posTime":"2026-11-05T19:11:30.327+01:00","taxId":"110976122","businessName":"Wolt d.o.o.",
          "locationName":"1316581-WOLT","address":"Масарикова 2-4   ","city":"БЕОГРАД","administrativeUnit":"Београд",
          "buyer":null,"buyerCostCenter":null,"cashier":"Wolt","requestedBy":"UF2KCYLT","referentDocumentNumber":null,
          "invoiceType":0,"transactionType":0,"payments":[{"paymentType":2,"amount":149.4000}]},
         "invoiceResult":{"totalAmount":149.4,"transactionTypeCounter":7772665,"totalCounter":7776377,
          "invoiceCounterExtension":"ПП","invoiceNumber":"UF2KCYLT-372A5WO0-7776377","signedBy":"372A5WO0",
          "sdcTime":"2026-11-05T19:13:30.765Z"},
         "journal":"text","isValid":true}
        """
        val dto = mapper.readValue<SufReceiptDTO>(json)
        assertEquals(true, dto.isValid)
        assertEquals("UF2KCYLT-372A5WO0-7776377", dto.invoiceResult.invoiceNumber)
        assertEquals(Instant.parse("2026-11-05T19:13:30.765Z"), dto.invoiceResult.sdcTime)
        assertEquals(
            0,
            BigDecimal("149.4").compareTo(
                dto.invoiceRequest.payments
                    .single()
                    .amount,
            ),
        )
        assertNull(dto.invoiceRequest.buyer)
    }
}
