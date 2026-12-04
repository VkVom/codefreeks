# Shared JSON contract

This directory owns the versioned boundary between the Android client and any later server or website.

- `schema/redacted-message.v1.schema.json` defines schema version 1.
- `examples/sbi-otp-scam.json` is a synthetic example matching that schema.
- `vectors/README.md` documents where shared validation vectors belong.

Only redacted output belongs in this contract. Never add screenshots, raw OCR, or original message text. Breaking changes require a new schema version.

Version 1 is frozen for the Phase 1 handoff. The readable contract copy is in [`../docs/contract.md`](../docs/contract.md). The Android serializer is covered by an exact SBI example serialization test; the Phase 1 `ResultSender` remains a no-op.
