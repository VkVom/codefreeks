# RedactedMessage contract — version 1

This is the frozen Android-to-server boundary. The machine-readable definition is [`../contract/schema/redacted-message.v1.schema.json`](../contract/schema/redacted-message.v1.schema.json); the synthetic positive example is [`../contract/examples/sbi-otp-scam.json`](../contract/examples/sbi-otp-scam.json).

```json
{
  "schemaVersion": 1,
  "bodyText": "SBI: Your account will be blocked today. Share OTP [OTP] now or visit http://sbi-kyc.xyz/verify",
  "senderHint": "VM-SBIINB",
  "receivedAtHint": { "timeText": "10:32 AM", "dateLabel": "Yesterday", "parsed": null },
  "redactions": [ { "type": "OTP", "count": 1 } ],
  "extracted": {
    "urls": ["http://sbi-kyc.xyz/verify"],
    "phones": [],
    "upiIds": [],
    "emails": [],
    "mentionedTimes": ["today"]
  },
  "ocrLanguage": "en",
  "ocrConfidence": 0.94,
  "timestamp": "2026-12-04T13:10:00+05:30"
}
```

## Field rules

- `schemaVersion` is the integer `1`.
- `bodyText` contains the on-device redacted message text. Credential values are replaced with placeholders such as `[OTP]` and `[PIN]`.
- `senderHint` is a best-effort visible sender label or `null`; clients must not invent a sender.
- `receivedAtHint` is an object containing `timeText`, `dateLabel`, and ISO date-time `parsed` values, each nullable; the whole field may also be `null`.
- `redactions` lists placeholder types and positive occurrence counts.
- `extracted` contains `urls`, `phones`, `upiIds`, `emails`, and `mentionedTimes` arrays. These entities remain visible by design.
- `ocrLanguage` is `en`, `hi`, `mixed`, or `unknown`; `ocrConfidence` is between 0 and 1 or `null`.
- `timestamp` is the ISO date-time when the redacted result was produced.
- Additional properties are rejected. Do not add screenshots, bitmaps, raw OCR, or original message text.

Version 1 is frozen. Additive or breaking changes require an explicitly reviewed schema version; breaking changes must use a new version rather than silently changing v1. Android sends this redacted payload to the configured server. The server validates and redacts it again, analyzes it, and stores the redacted payload and result for up to 24 hours. Screenshots and raw OCR text are never part of the contract.

## Verification

`RedactedMessageJsonTest.serializesSbiExampleExactlyAsContractV1` compares the compact serializer output byte-for-byte with the SBI example above. The full Android JVM unit suite passes (55 tests), and the debug APK assembles successfully.
