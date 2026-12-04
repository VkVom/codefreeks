package com.derne.scamchecker.redaction

import android.content.ComponentName
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Runs with Android's ICU regex engine, which differs from the local desktop JVM. */
@RunWith(AndroidJUnit4::class)
class RedactionAndroidCompatibilityTest {
    @Test
    fun consentActivityUsesAnIsolatedTaskSoFinishingItReturnsToTheScannedApp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val activityInfo = context.packageManager.getActivityInfo(
            ComponentName(context, com.derne.scamchecker.capture.ConsentActivity::class.java), 0
        )
        assertEquals("com.derne.scamchecker.capture.consent", activityInfo.taskAffinity)
    }

    @Test
    fun initializesRedactionPatternsAndRedactsWithoutCrashing() {
        val result = RedactionEngine.process("Your OTP is 482913 and fee 5000/-; balance 7000 rupees")
        assertEquals("Your OTP is [OTP] and fee 5000/-; balance 7000 rupees", result.redactedText)
    }
}
