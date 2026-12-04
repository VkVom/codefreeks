package com.derne.scamchecker.ocr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenProtectionTextPolicyTest {
    @Test
    fun recognizesExternalAppProtectionWarningCaseInsensitively() {
        assertTrue(ScreenProtectionTextPolicy.isProtectionWarning("App protection from external apps"))
        assertTrue(ScreenProtectionTextPolicy.isProtectionWarning("This app is protected from screen capture"))
    }

    @Test
    fun doesNotBlockAnOrdinaryMessageThatMentionsProtection() {
        assertFalse(ScreenProtectionTextPolicy.isProtectionWarning("Protect your account by using a strong password"))
    }
}
