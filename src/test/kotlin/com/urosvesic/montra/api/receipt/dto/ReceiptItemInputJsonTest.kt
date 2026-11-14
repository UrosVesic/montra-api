package com.urosvesic.montra.api.receipt.dto

import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tools.jackson.module.kotlin.jacksonMapperBuilder

class ReceiptItemInputJsonTest {
    private val mapper = jacksonMapperBuilder().build()

    @Test
    fun `item without id is a new item`() {
        val item = mapper.readValue("""{"name":"X","quantity":1,"unitPrice":10}""", ReceiptItemInput::class.java)
        assertInstanceOf(NewReceiptItem::class.java, item)
    }

    @Test
    fun `item with id is an existing item`() {
        val json = """{"id":"8c1f6f0e-6a1b-4a52-9a3a-1a2b3c4d5e6f","name":"X","quantity":1,"unitPrice":10}"""
        assertInstanceOf(ExistingReceiptItem::class.java, mapper.readValue(json, ReceiptItemInput::class.java))
    }

    @Test
    fun `explicit null id is rejected`() {
        assertThrows<Exception> {
            mapper.readValue("""{"id":null,"name":"X","quantity":1,"unitPrice":10}""", ReceiptItemInput::class.java)
        }
    }
}
