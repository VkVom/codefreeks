# Shared JSON contract

This directory owns the versioned boundary between the Android client and any later server or website.

- `schema/redacted-message.v1.schema.json` defines schema version 1.
- `examples/sbi-otp-scam.json` is a synthetic example matching that schema.
- `vectors/README.md` documents where shared validation vectors belong.

Only redacted output belongs in this contract. Never add screenshots, raw OCR, or original message text. Breaking changes require a new schema version.
