package com.derne.scamchecker.capture

/** Consent starts one reusable projection session; later taps request fresh frames in it. */
object CaptureSessionPolicy {
    data class RequestConsent(val scanAfterGrant: Boolean)

    fun onScan(sessionActive: Boolean): RequestConsent? =
        if (sessionActive) null else RequestConsent(scanAfterGrant = true)
}
