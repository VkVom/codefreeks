package com.derne.scamchecker.redaction

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksumsTest {
    @Test
    fun validatesLuhnVectors() {
        listOf("4111111111111111", "5555555555554444", "378282246310005").forEach {
            assertTrue("Expected Luhn-valid number: $it", Checksums.luhn(it))
        }
        assertFalse(Checksums.luhn("4111111111111112"))
    }

    @Test
    fun validatesVerhoeffVectors() {
        listOf("2363", "234567890124", "582346190738").forEach {
            assertTrue("Expected Verhoeff-valid number: $it", Checksums.verhoeff(it))
        }
        assertFalse(Checksums.verhoeff("582346190739"))
    }
}
