# Android app

Native Kotlin app for Scamly. Screen capture, OCR, and credential redaction run on device. The app sends only the shared redacted JSON contract to the configured Scamly server and displays its risk result.

`pipeline.RedactedMessageJson` emits the frozen v1 payload. `pipeline.ScanApiClient` sends it to `POST /api/v1/scans`; the server returns the stored scan id, redacted message, and analysis result.

## Build

Requires JDK 17 and Android SDK platform 36.

```powershell
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The app requires network access for server analysis. Release builds require HTTPS. Debug builds allow HTTP so a phone can connect to a development server on the same trusted network.

## Capture and pipeline

The first Scan tap starts a user-consented MediaProjection session and Android's visible capture indicator remains active for that session. Later Scan taps reuse the session and capture a fresh frame after briefly hiding the floating control. Choose **Entire screen** if you need to switch among WhatsApp, Messages, and email apps; choosing a single app limits the projection to that app. Tap Stop in the capture notification or system indicator to end the session. Android or the user may also end it when the phone locks. Screens protected with `FLAG_SECURE` remain unavailable.

OCR blocks are split into a sender hint, message body, and visible received-time hint before the on-device redaction engine runs. Capture frames and unredacted OCR text are not logged, saved, or sent. The server receives the redacted contract and returns the analysis to the phone; redacted records expire after 24 hours.

## Connect a phone

1. Start the web server using `../web/README.md` and configure `SCAMLY_MOBILE_API_KEY`.
2. In Scamly, enter the server base URL and that mobile API key under **Connect to your server**.
3. Save the connection, allow capture/overlay permissions, and start the floating scan button.
4. Open WhatsApp, scan a message, and review the server analysis in Scamly. The same record appears on the web dashboard after connecting with `SCAMLY_DASHBOARD_API_KEY`.

For local development on a phone, use the computer's LAN IP and start Next with `npm run dev -- --hostname 0.0.0.0`; keep both devices on the same trusted network. Debug builds allow HTTP. Use HTTPS for release builds.
