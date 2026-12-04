package com.derne.scamchecker.pipeline

import com.derne.scamchecker.model.RedactedMessage

/** Boundary for a future transport. Implementations must receive only redacted messages. */
fun interface ResultSender {
    fun send(message: RedactedMessage)
}

/** Phase 1 deliberately keeps results on device and performs no network or persistence work. */
object NoOpResultSender : ResultSender {
    override fun send(message: RedactedMessage) = Unit
}
