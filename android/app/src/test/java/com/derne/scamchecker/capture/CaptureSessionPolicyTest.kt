package com.derne.scamchecker.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureSessionPolicyTest {
    @Test
    fun activeSessionScansWithoutRequestingConsentAgain() {
        assertNull(CaptureSessionPolicy.onScan(sessionActive = true))
    }

    @Test
    fun firstScanRequestsConsentAndResumesAfterGrant() {
        assertEquals(CaptureSessionPolicy.RequestConsent(scanAfterGrant = true), CaptureSessionPolicy.onScan(sessionActive = false))
    }
}
