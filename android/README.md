# Android app

Native Kotlin app for the Scam Message Checker. Phase 1 keeps capture, OCR, and redaction on device and produces the shared redacted JSON contract.

`pipeline.RedactedMessageJson` emits the frozen v1 payload. `pipeline.ResultSender` currently uses `NoOpResultSender`; Phase 1 does not send results to a server. The contract and exact SBI example serialization are documented at `../docs/contract.md`.

## Build

Requires JDK 17 and Android SDK platform 36.

```powershell
./gradlew test assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Device installation and overlay/capture behavior require a connected test phone and are not covered by the JVM sample test.

The merged manifest removes network permissions inherited from dependencies. Do not add networking or upload behavior during Phase 1.

## Capture and pipeline

The first Scan tap starts a user-consented MediaProjection session and Android's visible capture indicator remains active for that session. Later Scan taps reuse the session and capture a fresh frame after briefly hiding the floating control. Choose **Entire screen** if you need to switch among WhatsApp, Messages, and email apps; choosing a single app limits the projection to that app. Tap Stop in the capture notification or system indicator to end the session. Android or the user may also end it when the phone locks. Screens protected with `FLAG_SECURE` remain unavailable.

OCR blocks are split into a sender hint, message body, and visible received-time hint before the existing on-device redaction engine runs. For email layouts without a recognizable short sender label, a `From:` line or email address in the top 40% of the message area can supply `senderHint`. Ambiguous multi-word text is kept in the body rather than guessed as a sender. The debug result screen displays the redacted message and extracted fields. Capture frames and unredacted OCR text are not logged, saved, or sent. Debug diagnostics contain only outcome, OCR block count, and elapsed timings.
