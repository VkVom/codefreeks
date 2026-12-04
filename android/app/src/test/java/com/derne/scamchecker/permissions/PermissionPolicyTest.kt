package com.derne.scamchecker.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionPolicyTest {
    @Test
    fun reportsOverlayAndNotificationPermissionsAsRequiredWhenMissing() {
        val state = PermissionPolicy.evaluate(
            apiLevel = 33,
            overlayGranted = false,
            notificationsGranted = false
        )

        assertEquals(GrantState.ACTION_REQUIRED, state.overlay)
        assertEquals(GrantState.ACTION_REQUIRED, state.notifications)
        assertFalse(state.allRequiredPermissionsGranted)
    }

    @Test
    fun reportsReadyAfterBothPermissionsAreGranted() {
        val state = PermissionPolicy.evaluate(
            apiLevel = 33,
            overlayGranted = true,
            notificationsGranted = true
        )

        assertEquals(GrantState.GRANTED, state.overlay)
        assertEquals(GrantState.GRANTED, state.notifications)
        assertTrue(state.allRequiredPermissionsGranted)
    }

    @Test
    fun reportsRevokedPermissionsAsRequiredOnTheNextCheck() {
        val state = PermissionPolicy.evaluate(
            apiLevel = 34,
            overlayGranted = false,
            notificationsGranted = true
        )

        assertEquals(GrantState.ACTION_REQUIRED, state.overlay)
        assertEquals(GrantState.GRANTED, state.notifications)
        assertFalse(state.allRequiredPermissionsGranted)
    }

    @Test
    fun notificationsAreNotRequiredBeforeAndroid13() {
        val state = PermissionPolicy.evaluate(
            apiLevel = 32,
            overlayGranted = true,
            notificationsGranted = false
        )

        assertEquals(GrantState.GRANTED, state.overlay)
        assertEquals(GrantState.NOT_REQUIRED, state.notifications)
        assertTrue(state.allRequiredPermissionsGranted)
    }
}
