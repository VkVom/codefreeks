package com.derne.scamchecker.redaction

internal object Keywords {
    val otp = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:o\.?t\.?p\.?|ओ\.?टी\.?पी\.?|one[ -]?time\s+(?:password|pin|code)|एक\s+बार\s+का\s+(?:पासवर्ड|पिन|कोड)|(?:verification|verify|security|confirmation|login|authentication)(?:\s+code)?|सत्यापन(?:\s+कोड)?|पुष्टिकरण(?:\s+कोड)?|सुरक्षा(?:\s+कोड)?|लॉगिन(?:\s+कोड)?|प्रमाणीकरण(?:\s+कोड)?|code|कोड)(?![\p{L}\p{N}])"""
    )

    val pin = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:upi\s+pin|atm\s+pin|mpin|pin|passcode|यूपीआई\s+पिन|एटीएम\s+पिन|एमपिन|पिन|पासकोड)(?![\p{L}\p{N}])(?!\s+(?:code|कोड|ಕೋಡ್))"""
    )

    val cvv = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:cvv2?|cvc|सीवीवी|सीवीसी|card\s+verification\s+(?:value|code))(?![\p{L}\p{N}])"""
    )

    val password = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:password|pwd|पासवर्ड|ಗುಪ್ತಪದ)(?![\p{L}\p{N}])"""
    )

    val aadhaar = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:aadhaar|aadhar|uidai|uid|आधार|ಆಧಾರ್)(?![\p{L}\p{N}])"""
    )

    val account = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:a\s*/\s*c|account|acct|ac|खाता(?:\s+(?:संख्या|नंबर))?|खाते|ಖಾತೆ)(?![\p{L}\p{N}])"""
    )

    val card = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:card|debit|credit|atm|कार्ड)(?![\p{L}\p{N}])"""
    )

    val postal = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:pin\s*code|pincode|zip|postal\s*code|पिन\s*कोड|डाक\s*कोड|ಪಿನ್\s*ಕೋಡ್|ಅಂಚೆ\s*ಕೋಡ್)(?![\p{L}\p{N}])"""
    )
}
