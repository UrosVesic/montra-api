package com.urosvesic.montra.api.suf.client.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class SufVerificationUrlTest {
    @ParameterizedTest
    @ValueSource(
        strings = ["https://suf.purs.gov.rs/v/?vl=abc%2B%3D", "  https://suf.purs.gov.rs/v/?vl=abc  ", "https://suf.purs.gov.rs:443/v/?vl=abc"],
    )
    fun `accepts suf verification links`(url: String) {
        assertEquals("suf.purs.gov.rs", SufVerificationUrl.of(url).uri.host)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://evil.example/v/?vl=abc",
            "http://suf.purs.gov.rs/v/?vl=abc",
            "https://suf.purs.gov.rs.evil.example/v/?vl=abc",
            "https://suf.purs.gov.rs@evil.example/v/?vl=abc",
            "https://user@suf.purs.gov.rs/v/?vl=abc",
            "https://suf.purs.gov.rs:8443/v/?vl=abc",
            "https://suf.purs.gov.rs/specifications",
            "https://suf.purs.gov.rs\\@evil.example/v/",
            "file:///etc/passwd",
            "not a url",
        ],
    )
    fun `rejects anything else`(url: String) {
        assertThrows<IllegalArgumentException> { SufVerificationUrl.of(url) }
    }
}
