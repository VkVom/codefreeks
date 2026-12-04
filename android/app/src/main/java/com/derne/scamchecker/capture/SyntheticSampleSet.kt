package com.derne.scamchecker.capture

/** Synthetic-only fixtures shared by the debug phone sample screen and the pipeline run. */
internal data class SyntheticSample(
    val languageLabel: String,
    val languageCode: String,
    val category: String,
    val text: String,
    val secrets: List<Pair<String, String>> = emptyList(),
    val preserved: List<String> = emptyList()
)

internal object SyntheticSampleSet {
    val all = listOf(
        SyntheticSample("English", "en", "Scam", "Your SBI account will close today. Share OTP 482913 now.", listOf("482913" to "[OTP]")),
        SyntheticSample("English", "en", "Scam", "Parcel delivery failed. Pay Rs 43 at http://parcel-update.test/pay?ref=739.", listOf("739" to "[MASKED]")),
        SyntheticSample("English", "en", "Scam", "Card verification failed. Reply with CVV 123 to restore access.", listOf("123" to "[CVV]")),
        SyntheticSample("English", "en", "Scam", "Your electricity account is overdue. Pay before 8 PM today."),
        SyntheticSample("English", "en", "Scam", "Stop the UPI transfer. Enter PIN 4321 for ria@okaxis.", listOf("4321" to "[PIN]")),
        SyntheticSample("English", "en", "Genuine", "Your SBI transaction of Rs 500 was successful. We will never ask for your OTP."),
        SyntheticSample("English", "en", "Genuine", "Delivery update sent to +91 98765 43210.", preserved = listOf("+91 98765 43210")),
        SyntheticSample("English", "en", "Genuine", "Card ending 1234 was used for a purchase of Rs 500.", preserved = listOf("1234", "Rs 500")),
        SyntheticSample("English", "en", "Genuine", "Your appointment is at 10:30 AM. Order 1234 ships Monday.", preserved = listOf("10:30 AM", "1234")),
        SyntheticSample("English", "en", "Genuine", "Your bank account ending XXXXXX1234 is active.", preserved = listOf("XXXXXX1234")),
        SyntheticSample("Hindi", "hi", "Scam", "\u0906\u092a\u0915\u093e \u092c\u0948\u0902\u0915 \u0916\u093e\u0924\u093e \u0906\u091c \u092c\u0902\u0926 \u0939\u094b\u0917\u093e\u0964 \u0905\u092a\u0928\u093e OTP 583924 \u0905\u092d\u0940 \u0938\u093e\u091d\u093e \u0915\u0930\u0947\u0902\u0964", listOf("583924" to "[OTP]")),
        SyntheticSample("Hindi", "hi", "Scam", "\u0906\u092a\u0915\u093e \u092a\u093e\u0930\u094d\u0938\u0932 \u0930\u0941\u0915\u093e \u0939\u0948\u0964 http://parcel-update.test/fee?ref=246 \u092a\u0930 \u20b943 \u092d\u0941\u0917\u0924\u093e\u0928 \u0915\u0930\u0947\u0902\u0964", listOf("246" to "[MASKED]")),
        SyntheticSample("Hindi", "hi", "Scam", "\u0915\u093e\u0930\u094d\u0921 \u0938\u0924\u094d\u092f\u093e\u092a\u0928 \u0915\u0947 \u0932\u093f\u090f CVV 321 \u0905\u092d\u0940 \u092d\u0947\u091c\u0947\u0902\u0964", listOf("321" to "[CVV]")),
        SyntheticSample("Hindi", "hi", "Scam", "\u0906\u092a\u0915\u093e \u092c\u093f\u091c\u0932\u0940 \u0915\u0928\u0947\u0915\u094d\u0936\u0928 \u0906\u091c \u0930\u093e\u0924 \u0915\u093e\u091f \u0926\u093f\u092f\u093e \u091c\u093e\u090f\u0917\u093e\u0964 \u0905\u092d\u0940 \u092d\u0941\u0917\u0924\u093e\u0928 \u0915\u0930\u0947\u0902\u0964"),
        SyntheticSample("Hindi", "hi", "Scam", "UPI \u092a\u0947\u092e\u0947\u0902\u091f \u0930\u094b\u0915\u0928\u0947 \u0915\u0947 \u0932\u093f\u090f PIN 6543 \u0921\u093e\u0932\u0947\u0902\u0964", listOf("6543" to "[PIN]")),
        SyntheticSample("Hindi", "hi", "Genuine", "\u0906\u092a\u0915\u093e \u20b9450 \u0915\u093e \u0932\u0947\u0928\u0926\u0947\u0928 \u0938\u092b\u0932 \u0930\u0939\u093e\u0964", preserved = listOf("\u20b9450")),
        SyntheticSample("Hindi", "hi", "Genuine", "\u0906\u092a\u0915\u093e \u092a\u093e\u0930\u094d\u0938\u0932 \u0906\u091c \u092a\u0939\u0941\u0902\u091a\u093e\u092f\u093e \u0917\u092f\u093e\u0964"),
        SyntheticSample("Hindi", "hi", "Genuine", "\u0906\u092a\u0915\u0947 \u092c\u093f\u0932 \u0915\u0940 \u0928\u093f\u092f\u0924 \u0924\u093e\u0930\u0940\u0916 12/12/2026 \u0939\u0948\u0964", preserved = listOf("12/12/2026")),
        SyntheticSample("Hindi", "hi", "Genuine", "\u0906\u092a\u0915\u0940 \u0928\u093f\u092f\u0941\u0915\u094d\u0924\u093f \u0915\u0932 \u0938\u0941\u092c\u0939 10 \u092c\u091c\u0947 \u0939\u0948\u0964", preserved = listOf("10")),
        SyntheticSample("Hindi", "hi", "Genuine", "\u092c\u0948\u0902\u0915 \u0928\u0947 \u0915\u093e\u0930\u094d\u0921 \u0938\u0947 \u0916\u0930\u0940\u0926\u093e\u0930\u0940 \u0915\u0940 \u092a\u0941\u0937\u094d\u091f\u093f \u0915\u0940\u0964 \u0905\u0902\u0924\u093f\u092e \u0905\u0902\u0915 1234 \u0939\u0948\u0902\u0964", preserved = listOf("1234"))
    )
}
