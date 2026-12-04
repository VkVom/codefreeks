package com.derne.scamchecker.privacy

/** Log boundary: callers can submit only non-sensitive enum/count metadata. */
object SafeLog {
    fun interface Sink { fun record(decision: GateDecision, violationCount: Int, repairedFieldCount: Int) }
    @Volatile var sink: Sink = Sink { _, _, _ -> }
    fun gate(report: GateReport) = sink.record(report.decision, report.violations.size, report.repairedFields.size)
}
