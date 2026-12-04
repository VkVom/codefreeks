package com.derne.scamchecker.permissions

enum class GrantState {
    GRANTED,
    ACTION_REQUIRED,
    NOT_REQUIRED
}

data class PermissionSnapshot(
    val overlay: GrantState,
    val notifications: GrantState
) {
    val allRequiredPermissionsGranted: Boolean
        get() = overlay == GrantState.GRANTED && notifications != GrantState.ACTION_REQUIRED
}

object PermissionPolicy {
    private const val ANDROID_13_API = 33

    fun evaluate(
        apiLevel: Int,
        overlayGranted: Boolean,
        notificationsGranted: Boolean
    ): PermissionSnapshot = PermissionSnapshot(
        overlay = if (overlayGranted) GrantState.GRANTED else GrantState.ACTION_REQUIRED,
        notifications = when {
            apiLevel < ANDROID_13_API -> GrantState.NOT_REQUIRED
            notificationsGranted -> GrantState.GRANTED
            else -> GrantState.ACTION_REQUIRED
        }
    )
}
