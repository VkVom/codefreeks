package com.derne.scamchecker.model

data class Box(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

data class OcrBlock(
    val text: String,
    val box: Box,
    val confidence: Float? = null
)

data class RedactionResult(
    val redactedText: String,
    val redactions: List<Redaction>,
    val extracted: Extracted
)
