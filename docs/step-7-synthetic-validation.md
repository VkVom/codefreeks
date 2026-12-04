# Step 7: synthetic sample validation

## Fixture run

`SyntheticSampleRunTest` runs 20 synthetic English and Hindi messages through the on-device layout and redaction pipeline with OCR blocks supplied as fixture data. It asserts each message's language and synthetic sender, verifies the expected credential value is absent after redaction, and checks that the corresponding placeholder is present.

| # | Language | Fixture type | Pipeline check |
|---:|---|---|---|
| 1 | English | Scam | OTP redacted |
| 2 | English | Scam | URL query value masked |
| 3 | English | Scam | CVV redacted |
| 4 | English | Scam | No credential fixture |
| 5 | English | Scam | PIN redacted |
| 6 | English | Genuine | No credential fixture |
| 7 | English | Genuine | Phone number preserved |
| 8 | English | Genuine | Ordinary amount and card suffix preserved |
| 9 | English | Genuine | Time and order reference preserved |
| 10 | English | Genuine | Masked account suffix preserved |
| 11 | Hindi | Scam | OTP redacted |
| 12 | Hindi | Scam | URL query value masked |
| 13 | Hindi | Scam | CVV redacted |
| 14 | Hindi | Scam | No credential fixture |
| 15 | Hindi | Scam | PIN redacted |
| 16 | Hindi | Genuine | Ordinary transaction amount preserved |
| 17 | Hindi | Genuine | Delivery notice preserved |
| 18 | Hindi | Genuine | Date preserved |
| 19 | Hindi | Genuine | Appointment time preserved |
| 20 | Hindi | Genuine | Ordinary card suffix preserved |

**Result:** 20/20 pipeline fixtures passed. The test checks zero leakage for every fixture value marked as a credential and checks the expected placeholder. This is a JVM pipeline test with synthetic OCR blocks; it does not measure ML Kit recognition accuracy.

## Device run

Device: Vivo V2403 / V2403i, Android 16 (API 36). The Android chooser was set to **Entire screen**. The user reports that all 20 samples completed successfully in one-consent-session operation, including repeat scans.

| Samples | Outcome | Per-sample timing/block counts |
|---|---|---|
| 1–20 | `OCR_COMPLETE` (user-confirmed) | Not provided with the completion confirmation |

Earlier development attempts had timeouts and one session end when the phone locked. These are resolved for the user's completed run; the previous failure observations are retained here as debugging history, not as the final Step 7 result. The successful user run did not include a per-sample metrics table, so timing and OCR block counts are not inferred. Synthetic pipeline tests independently passed all 20 fixtures with zero expected credential leaks. No frame or OCR message text is retained in this report.
