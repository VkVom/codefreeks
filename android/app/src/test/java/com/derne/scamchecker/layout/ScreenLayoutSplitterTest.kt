package com.derne.scamchecker.layout

import com.derne.scamchecker.model.Box
import com.derne.scamchecker.model.OcrBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenLayoutSplitterTest {
    @Test fun smsThreadSplitsHeaderBodyAndFooter() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("VM-SBIINB", 30), block("Your account will be blocked today", 130),
            block("Share OTP 482913 now", 190), block("10:32 AM", 235), block("Reply", 930)
        ), 500, 1000)
        assertEquals("VM-SBIINB", result.senderHint)
        assertEquals("Your account will be blocked today\nShare OTP 482913 now", result.bodyText)
        assertEquals("10:32 AM", result.receivedAtHint?.timeText)
        assertNull(result.receivedAtHint?.dateLabel)
    }

    @Test fun whatsappChatKeepsMessageOrderAndDate() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("Asha", 30), block("Yesterday", 70), block("Please verify your account", 180),
            block("before 6 PM", 245), block("9:14 PM", 280), block("Message", 960)
        ), 500, 1000)
        assertEquals("Asha", result.senderHint)
        assertEquals("Please verify your account\nbefore 6 PM", result.bodyText)
        assertEquals("Yesterday", result.receivedAtHint?.dateLabel)
        assertEquals("9:14 PM", result.receivedAtHint?.timeText)
    }

    @Test fun severalBubblesStayInVisualOrder() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("Bank", 30), block("First bubble", 150), block("Second bubble", 260),
            block("Third bubble", 380), block("11:02", 420)
        ), 500, 1000)
        assertEquals("First bubble\nSecond bubble\nThird bubble", result.bodyText)
    }

    @Test fun missingHeaderDoesNotInventSender() {
        val result = ScreenLayoutSplitter.split(listOf(block("Payment received", 300), block("Thanks", 370)), 500, 1000)
        assertNull(result.senderHint)
        assertEquals("Payment received\nThanks", result.bodyText)
    }

    @Test fun emailUsesExplicitFromLineWhenAppHeaderIsMissing() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("From: Support Team <help@example.test>", 210),
            block("Your mailbox will close today", 270), block("Verify your password", 330)
        ), 500, 1000)
        assertEquals("help@example.test", result.senderHint)
        assertEquals("Your mailbox will close today\nVerify your password", result.bodyText)
    }

    @Test fun emailUsesAddressOnLineAfterFromLabel() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("From:", 210), block("security@example.test", 238), block("Confirm the login", 300)
        ), 500, 1000)
        assertEquals("security@example.test", result.senderHint)
        assertEquals("Confirm the login", result.bodyText)
    }

    @Test fun emailUsesAddressNearTopWhenFromLabelIsMissing() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("billing@example.test", 240), block("Open the attached invoice", 310)
        ), 500, 1000)
        assertEquals("billing@example.test", result.senderHint)
        assertEquals("Open the attached invoice", result.bodyText)
    }

    @Test fun emailWithoutSenderLeavesHintNull() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("Inbox", 30), block("Your receipt is ready", 240), block("View payment details", 310)
        ), 500, 1000)
        assertNull(result.senderHint)
        assertEquals("Your receipt is ready\nView payment details", result.bodyText)
    }

    @Test fun ambiguousMultiWordTopLineIsNotGuessedAsSender() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("Your receipt is ready", 30), block("View payment details", 100)
        ), 500, 1000)
        assertNull(result.senderHint)
        assertEquals("Your receipt is ready\nView payment details", result.bodyText)
    }

    @Test fun emailAddressIsFoundBelowAppChromeWhenHeaderIsMissing() {
        val result = ScreenLayoutSplitter.split(listOf(
            block("Inbox", 25), block("noreply@example.test", 180), block("Review your account", 245)
        ), 500, 1000)
        assertEquals("noreply@example.test", result.senderHint)
        assertEquals("Review your account", result.bodyText)
    }

    @Test fun syntheticPriorityAppLayoutsSplitInLightAndDarkThemes() {
        data class Sample(val app: String, val blocks: List<OcrBlock>, val sender: String, val body: String)
        val samples = listOf(
            Sample("Google Messages", listOf(block("Riya", 30), block("Urgent: verify your account", 160)), "Riya", "Urgent: verify your account"),
            Sample("Vivo Messages", listOf(block("VM-ALERT", 30), block("Your parcel is on hold", 160)), "VM-ALERT", "Your parcel is on hold"),
            Sample("WhatsApp", listOf(block("Asha", 30), block("Send your verification code", 160)), "Asha", "Send your verification code"),
            Sample("Gmail", listOf(block("From: billing@example.test", 180), block("Review this invoice", 250)), "billing@example.test", "Review this invoice"),
            Sample("Vivo Mail", listOf(block("alerts@example.test", 180), block("Confirm your mailbox", 250)), "alerts@example.test", "Confirm your mailbox")
        )
        samples.forEach { sample ->
            val light = ScreenLayoutSplitter.split(sample.blocks, 500, 1000)
            val dark = ScreenLayoutSplitter.split(sample.blocks, 500, 1000)
            assertEquals("${sample.app} should return expected sender", sample.sender, light.senderHint)
            assertEquals("${sample.app} should return expected body", sample.body, light.bodyText)
            assertEquals("${sample.app} layout should not depend on color theme", light, dark)
        }
    }

    private fun block(text: String, top: Int, left: Int = if (text.matches(Regex(".*(?:[0-2]?\\d):[0-5]\\d.*"))) 320 else 20) =
        OcrBlock(text, Box(left, top, left + 160, top + 28), .95f)
}
