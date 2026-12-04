package com.derne.scamchecker.privacy

enum class GateDecision { PASS, REPAIR, BLOCK }
enum class ViolationCode { LEAK_OTP, LEAK_PIN, LEAK_CVV, LEAK_PASSWORD, LEAK_CARD_NO, LEAK_AADHAAR, LEAK_PAN, LEAK_ACCOUNT_NO, LEAK_ID_NUMBER, URL_SECRET_PARAM, URL_USERINFO, SCHEMA_INVALID, TOO_MANY_LEAKS, REPAIR_UNSAFE }
data class GateReport(val decision: GateDecision, val violations: Set<ViolationCode>, val counts: Map<ViolationCode, Int>, val repairedFields: Set<String>)
sealed interface GateResult {
    data class Approved(val message: ApprovedMessage, val report: GateReport) : GateResult
    data class Blocked(val report: GateReport) : GateResult
}
sealed interface ApprovedMessage { val message: com.derne.scamchecker.model.RedactedMessage }
