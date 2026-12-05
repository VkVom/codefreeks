# Shared JSON contract

This directory owns the versioned boundary between the Android client and Scamly server.

- `schema/redacted-message.v1.schema.json` defines schema version 1.
- `examples/sbi-otp-scam.json` is a synthetic example matching that schema.
- `vectors/README.md` documents where shared validation vectors belong.

Only on-device redacted output belongs in this contract. Never add screenshots, raw OCR, or original message text. The server validates and redacts the payload again before analysis. Breaking changes require a new schema version.

Version 1 is frozen. The readable contract copy is in [`../docs/contract.md`](../docs/contract.md). The Android serializer is covered by an exact SBI example serialization test.
