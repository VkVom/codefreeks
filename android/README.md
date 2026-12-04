# Android app

Native Kotlin app for the Scam Message Checker. Phase 1 keeps capture, OCR, and redaction on device and produces the shared redacted JSON contract.

## Build

Requires JDK 17 and Android SDK platform 36.

```powershell
./gradlew test assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Device installation and overlay/capture behavior require a connected test phone and are not covered by the JVM sample test.

The merged manifest removes network permissions inherited from dependencies. Do not add networking or upload behavior during Phase 1.
