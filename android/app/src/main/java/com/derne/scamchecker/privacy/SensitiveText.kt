package com.derne.scamchecker.privacy

/** Prevents accidental disclosure when a text-bearing value is included in diagnostics. */
class SensitiveText(private val value: String) {
    fun revealForGate(): String = value
    override fun toString() = "[REDACTED len=${value.length}]"
}
