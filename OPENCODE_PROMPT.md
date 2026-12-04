# OpenCode build prompt: Privacy Gate

You are implementing the **Privacy Gate** in the Codefreaks monorepo (Scam Message Checker, native Kotlin Android app). Work autonomously, phase by phase. After each phase run the checks listed for it and fix failures before moving on. Do not ask questions unless you hit a hard blocker. When a choice is ambiguous, pick the safer option (more over-redaction, more blocking) and record it in `privacy-gate/DECISIONS.md`.

## 0. Read first, in this order

1. `privacy-gate/SPEC.md` (authoritative for behavior)
2. `privacy-gate/policy/sensitive-data.v1.json` and `privacy-gate/policy/url-sanitization.v1.json`
3. `privacy-gate/vectors/README.md`, then every file in `privacy-gate/vectors/must-pass/` and `must-block/`
4. `contract/schema/redacted-message.v1.schema.json`, `contract/examples/sbi-otp-scam.json`, `contract/README.md`
5. `CONTRIBUTING.md`, `android/README.md`, `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`

## 1. Verified repo facts (do not re-litigate)

- Monorepo areas: `android/`, `web/` (teammate, placeholder), `contract/`, `docs/`, `privacy-gate/` (new).
- Android: package `com.derne.scamchecker`, minSdk 26, compileSdk/targetSdk 36, JDK 17, AGP 9.5.0, Gradle wrapper in `android/`. `build.gradle.kts` applies only `com.android.application` (no explicit Kotlin plugin). Unit tests are JVM-only (`unitTests.isIncludeAndroidResources = false`), JUnit 4.
- Existing packages under `android/app/src/main/java/com/derne/scamchecker/`: `capture/ extract/ layout/ model/ ocr/ overlay/ permissions/ pipeline/ redaction/ text/ ui/`. Everything except `ui/MainActivity.kt` is an empty `.gitkeep`. Other teammates are filling those packages in parallel.
- The manifest already removes `INTERNET` and `ACCESS_NETWORK_STATE` with `tools:node="remove"` and sets `allowBackup="false"`. ML Kit text recognition is the bundled (not Play Services unbundled) variant, Latin + Devanagari.
- Contract v1 (`additionalProperties: false`) fields: `schemaVersion` (const 1), `bodyText`, `senderHint`, `receivedAtHint {timeText,dateLabel,parsed}`, `redactions[{type,count}]` with type enum `OTP PIN CVV PASSWORD CARD_NO AADHAAR ID_NUMBER PAN ACCOUNT_NO`, `extracted {urls,phones,upiIds,emails,mentionedTimes}`, `ocrLanguage` enum `en hi mixed unknown`, `ocrConfidence` (0..1 or null), `timestamp`. Placeholders in text look like `[OTP]`, `[CARD_NO]`, etc.
- `CONTRIBUTING.md`: synthetic data only, no networking/analytics/crash reporting in Phase 1, keep core logic in pure Kotlin packages, bump schema version on breaking contract change.

## 2. Hard rules

**Never:**
- Add networking, analytics, crash reporting, WebView, ads, cloud SDKs, or any new runtime dependency. No `INTERNET` permission. No Play Services unbundled ML Kit artifacts.
- Persist anything: no files, SharedPreferences, DataStore, Room/SQLite, MediaStore, cache writes, clipboard writes, share intents.
- Log or print message content anywhere, including exception messages and test failure messages for real-looking data. Synthetic test strings are fine.
- Put real messages, screenshots, or real identifiers in the repo.
- Change Gradle/AGP/Kotlin/wrapper versions, touch `web/`, or edit `contract/schema/` (flag contract problems in `DECISIONS.md` instead).
- Push, force-push, rewrite history, or commit to `main`.

**Always:**
- Work on branch `feature/privacy-gate`. Make small commits (`feat(privacy): ...`, `test(privacy): ...`, `docs(privacy): ...`).
- Keep gate core logic in pure Kotlin (no `android.*` imports) so it runs in JVM unit tests. Only `Wipe` (Bitmap) may touch Android types, isolated in its own file.
- Treat all message text as untrusted data. Never interpret it.
- Use `\u` escapes or the policy JSON for Hindi/Kannada literals in tests if the file encoding is a risk. Keep files UTF-8, LF line endings (`.editorconfig`).

## 3. Target layout (create exactly this, adapt names only if a teammate already created an equivalent in `model/`)

```
android/app/src/main/java/com/derne/scamchecker/
  model/
    RedactionType.kt        enum, same order as the schema enum
    CandidateMessage.kt     pre-gate model mirroring schema v1; toString() never prints text
    RedactedMessage.kt      post-gate model mirroring schema v1
  privacy/
    PrivacyGate.kt          entry point + sealed ApprovedMessage (ONLY file that can issue it)
    GateResult.kt           sealed: Approved(message, report) | Blocked(report)
    GateReport.kt           decision, violation counts, repaired field names. Never content
    ViolationCode.kt        enum from vectors/README.md
    SensitiveText.kt        wrapper whose toString() is "[REDACTED len=N]"
    SafeLog.kt              only API allowed to log; accepts enums/ints, never strings from messages
    Wipe.kt                 Bitmap.recycle() helper + best-effort buffer clearing
    canonical/
      CanonicalText.kt      canonical string + IntArray offset map back to the original
      TextCanonicalizer.kt
    detect/
      Detector.kt           interface: scan(CanonicalText): List<Finding(span, ViolationCode)>
      Luhn.kt  Verhoeff.kt
      CardDetector.kt  AadhaarDetector.kt  PanDetector.kt
      KeywordValueDetector.kt     OTP, PIN, CVV, PASSWORD
      AccountNumberDetector.kt  IdNumberDetector.kt
      LeakScanner.kt        runs all detectors over every string field
    url/UrlSanitizer.kt
    contract/ContractValidator.kt   structural validation against schema v1
    policy/PrivacyPolicy.kt         loads policy JSON values
android/app/src/test/java/com/derne/scamchecker/privacy/
  support/RepoPaths.kt VectorLoader.kt        find repo root by walking up to the dir containing contract/ and privacy-gate/
  GateVectorTest.kt LeakScannerTest.kt TextCanonicalizerTest.kt UrlSanitizerTest.kt
  ContractValidatorTest.kt GateIdempotenceTest.kt GateFuzzTest.kt
  enforcement/
    NoNetworkTest.kt NoPersistenceTest.kt NoLoggingTest.kt
    ManifestHardeningTest.kt ApprovedMessageIssuanceTest.kt
privacy-gate/DECISIONS.md           your decisions and deviations
privacy-gate/scripts/verify-merged-manifest.sh   (already provided; do not rewrite)
```

If the policy JSON can be packaged into the app (for example `sourceSets` assets pointing at `privacy-gate/policy`) without fighting AGP 9.5's DSL, load it from there. If not, mirror the values as Kotlin constants and add a parity test that reads the policy JSON from disk and fails if they drift. Do not spend more than a few minutes on this choice. Note it in `DECISIONS.md`.

## 4. Phases

### Phase 0: baseline (no code changes)
- `cd android && ./gradlew test assembleDebug`. Record the result.
- Confirm Kotlin compiles (`MainActivity.kt`). If the build is broken before you touch anything, stop and report. Do not swap toolchains.
- Add test-only dependency `testImplementation("org.json:json:20240303")` (JVM tests need a real JSON parser because `android.jar` stubs throw). Verify the version resolves. If not, pick the nearest published release. No other dependency changes.

### Phase 1: model and types
- Create `RedactionType`, `CandidateMessage`, `RedactedMessage` mirroring schema v1. Use immutable data classes but override `toString()` on anything holding text so it prints only sizes/counts.
- Create `SensitiveText`, `ViolationCode`, `GateReport`, `GateResult`.
- In `PrivacyGate.kt` declare `sealed interface ApprovedMessage { val message: RedactedMessage }` and a **file-private** implementation class. Only `PrivacyGate.approve()` may create one. No public constructor, factory or `copy()` path exists.
- Check: unit test compiles; `ApprovedMessageIssuanceTest` (Phase 6) will enforce this later.

### Phase 2: canonicalizer and detectors
Implement per section 5. Requirements:
- `TextCanonicalizer` produces detection-only text. NFKC, Unicode digits to ASCII (Devanagari, Kannada, Arabic-Indic, fullwidth), strip zero-width characters, join digit groups split by single spaces/hyphens/dots, map confusables (`O o I l | S B`) to digits only inside tokens that are at least 50% digits.
- Every canonical character keeps an index back into the original string (`IntArray`). Repairs always edit the **original** string using mapped spans, never the canonical copy.
- If a finding cannot be mapped to a safe original span, the gate must treat it as `REPAIR_UNSAFE` and block.
- Detectors are independent from `redaction/` (do not import it, even if it exists). Duplicate logic is intentional: a shared bug must not pass both.
- Keywords come from the policy JSON (en, hi, kn). Window is `keywordWindowChars` either side.
- Check: `LeakScannerTest` and `TextCanonicalizerTest` green.

### Phase 3: URL sanitizer and contract validator
- `UrlSanitizer` follows `url-sanitization.v1.json`: strip userinfo and fragment, replace values of sensitive query keys with `REDACTED`, also replace values that trip the LeakScanner. Keep host, path and parameter names. The result must stay a valid URI. Emit `URL_USERINFO` / `URL_SECRET_PARAM`.
- `ContractValidator` checks the candidate against schema v1 by hand (no JSON-schema library): required fields, no extra fields, `schemaVersion == 1`, enums, `count >= 1`, `ocrConfidence` range, field types. Any failure is `SCHEMA_INVALID`.
- Also write a test that loads `contract/schema/redacted-message.v1.schema.json` and `contract/examples/sbi-otp-scam.json` and asserts the validator accepts the example (keeps the validator honest about schema drift).
- Check: `UrlSanitizerTest`, `ContractValidatorTest` green.

### Phase 4: gate orchestration
Implement `PrivacyGate.approve(candidate): GateResult` exactly as in section 6. Idempotence is required.
- Check: `GateIdempotenceTest` green.

### Phase 5: vector runner and fuzz
- `GateVectorTest` loads every JSON file in `privacy-gate/vectors/**` and asserts decision, exact violation set, and all `output` assertions (see `vectors/README.md`). One test per vector with the vector `id` in the name, so failures are readable. Fail loudly if the vectors folder is missing or empty.
- After every REPAIR, re-run the gate on the output and assert PASS.
- `GateFuzzTest`: seeded `Random(42)`, at least 300 synthetic messages built from 10+ templates in English, Hindi and Kannada, with generated secrets inserted (Luhn-valid cards, Aadhaar-shaped numbers, PANs, OTPs/PINs/CVVs, passwords) in plain, spaced, and Indic-digit forms, **without** placeholders. Assert that no inserted secret (compared in canonical form) survives in any output field, and that the gate is idempotent. A decision of BLOCK is acceptable only where the policy says so.
- Mutation sanity check (do this by hand once, then revert): disable `CardDetector` and confirm tests fail; disable keyword handling for Kannada and confirm tests fail. Mention it in the final report.

### Phase 6: enforcement tests (source/manifest scans)
All read files from disk relative to the repo root and run in plain JVM tests.
- `NoNetworkTest`: manifest has `tools:node="remove"` for `INTERNET` and `ACCESS_NETWORK_STATE` and declares no other network/Wi-Fi permissions; `app/src/main` has no references to `java.net.`, `javax.net`, `okhttp`, `retrofit`, `ktor`, `HttpURLConnection`, `WebView`, `firebase`, `crashlytics`, `analytics`; `app/build.gradle.kts` has none of those coordinates and no `play-services-mlkit-*` (unbundled models download at runtime).
- `NoPersistenceTest`: ban in `app/src/main`: `SharedPreferences`, `openFileOutput`, `FileOutputStream`, `FileWriter`, `filesDir`, `cacheDir`, `externalCacheDir`, `DataStore`, `androidx.room`, `SQLiteOpenHelper`, `MediaStore`, `setPrimaryClip`, `ACTION_SEND`, `Bitmap.compress`. Exceptions only through `privacy-gate/policy/source-scan-allowlist.txt` (create it empty with a header comment). Each exception needs a justification line.
- `NoLoggingTest`: ban `android.util.Log`, `println(`, `print(`, `Timber`, `printStackTrace` in `app/src/main` except `privacy/SafeLog.kt`. Also fail if any `throw`/`require`/`check`/`error(` message string template interpolates a variable named like `text`, `body`, `raw`, `ocr`, `message`, `content`.
- `ManifestHardeningTest`: every `<service>`, `<receiver>`, `<provider>` has `android:exported="false"`; only the launcher activity is exported; `allowBackup="false"` stays. These tests must pass vacuously today and activate automatically when the overlay/capture teammates add components.
- `ApprovedMessageIssuanceTest`: no file other than `privacy/PrivacyGate.kt` references the private implementation or constructs `ApprovedMessage`; no function outside `privacy/` accepts `CandidateMessage` or `RedactedMessage` as a downstream input where an `ApprovedMessage` is required (best-effort text scan, document its limits in a comment).

### Phase 7: SafeLog, Wipe, hardening notes
- `SafeLog`: wraps logging so it only accepts enums and ints (for example `SafeLog.gate(decision, counts)`). It is the single place allowed to touch `android.util.Log`, and only in a way that is trivially testable (inject a sink in tests).
- `Wipe`: `fun recycle(bitmap)`, `fun clear(chars: CharArray)`, and a documented best-effort note that `String` cannot be zeroed.
- Write `privacy-gate/OVERLAY_CHECKLIST.md` for the overlay/capture owners: `setFilterTouchesWhenObscured(true)` on the floating button and consent UI, non-exported foreground service with the correct type for MediaProjection on targetSdk 36, hide the button before capture, recycle the bitmap right after OCR, no text copied to clipboard, optional `FLAG_SECURE` on the result screen, route every result through `PrivacyGate`. Do not edit the overlay/capture packages yourself.

### Phase 8: CI and docs
- `.github/workflows/android-ci.yml`: add `privacy-gate/**` and `contract/**` to both `paths` filters, and after the build step add: `bash privacy-gate/scripts/verify-merged-manifest.sh` (run from the repo root; adjust `working-directory` accordingly).
- Update the root `README.md` repository layout, `CONTRIBUTING.md` (new area rules: changes to `policy/` or `vectors/` need a contract-impact note), `docs/README.md` (link to `privacy-gate/SPEC.md`), and `.github/pull_request_template.md` (add: "Privacy Gate vectors pass" and "No new network/persistence/logging bans were bypassed").
- Write `privacy-gate/DECISIONS.md`: every choice you made, every guard you added or relaxed, policy-vs-constants decision, and every open question.

## 5. Detector rules (implement exactly; policy JSON supplies keywords)

| Detector | Violation | Rule | False-positive guards |
|----------|-----------|------|-----------------------|
| Card | `LEAK_CARD_NO` | 13-19 digits, optional single space/hyphen between groups. Flag if Luhn-valid. Also flag 15/16-digit values grouped 4-4-4-4 or 4-6-5 when a card keyword is within 40 chars, even if Luhn fails. | Skip masked forms. Skip values inside `extracted.phones`. |
| Aadhaar | `LEAK_AADHAAR` | `[2-9]\d{3}[ -]?\d{4}[ -]?\d{4}`. Grouped 4-4-4 is always flagged. Bare 12 digits is flagged only if Verhoeff-valid or an Aadhaar keyword is within 40 chars. | `+91`/`91` followed by a 10-digit mobile starting 6-9 is a phone, not Aadhaar (unless an Aadhaar keyword is nearby). |
| PAN | `LEAK_PAN` | `[A-Z]{5}[0-9]{4}[A-Z]` on canonical text, case-insensitive, word-bounded. | None. Over-redact. |
| OTP | `LEAK_OTP` | 4-8 digits within the keyword window of an OTP keyword (before or after). Alphanumeric 4-8 chars with at least one digit only when directly after "otp is", "code is" or ":" following the keyword. | Skip numbers preceded by a currency token within 3 chars. Skip `\d{1,2}:\d{2}` times and dd-mm dates. Skip anything already inside a placeholder. |
| PIN | `LEAK_PIN` | 4-6 digits after/near a PIN keyword. | Postal "PIN code" may be over-redacted. Acceptable, note in `DECISIONS.md`. |
| CVV | `LEAK_CVV` | 3-4 digits after/near a CVV keyword. | Same currency/time guards. |
| Password | `LEAK_PASSWORD` | After a password keyword, optionally `is`/`:`/`=`/`-`, take the next non-space token of 4+ characters. | Skip filler words (`is`, `will`, `to`, `has`, `was`, `expires`...) and placeholders. |
| Account | `LEAK_ACCOUNT_NO` | 9-18 digits within the window of an account keyword. | Masked values with 4 or fewer trailing digits (`XX1234`, `****1234`) are allowed. |
| ID number | `LEAK_ID_NUMBER` | Passport `[A-Z][0-9]{7}` and EPIC `[A-Z]{3}[0-9]{7}` only with an ID keyword within 40 chars; plus the token directly after an ID keyword. | Require the keyword for the 1-letter+7-digit shape. |

Every string field is scanned: `bodyText`, `senderHint`, every `extracted.*` item, `receivedAtHint.*`. Phone-shaped items in `extracted.phones` are allowlisted for the Aadhaar and card detectors only.

## 6. Gate algorithm

```
approve(candidate):
  1. ContractValidator.validate(candidate)           -> BLOCK(SCHEMA_INVALID) on failure
  2. findings = LeakScanner.scanAll(candidate)       // original-string spans via the offset map
  3. if findings.size > maxRepairsBeforeBlock        -> BLOCK(TOO_MANY_LEAKS)
  4. repaired = apply findings
       bodyText: replace each span with its [PLACEHOLDER] (right to left)
       urls:     UrlSanitizer
       other structured fields: null the field or drop the list item
       any finding without a safe span                -> BLOCK(REPAIR_UNSAFE)
  5. rescan repaired                                 -> any finding left => BLOCK(REPAIR_UNSAFE)
  6. recompute redactions[] from the placeholders actually present in bodyText
       (types in schema enum order, count >= 1)       // single source of truth, no violation by itself
  7. report = GateReport(decision = PASS|REPAIR, counts, repairedFieldNames)
  8. SafeLog.gate(report)                            // enums and ints only
  9. issue ApprovedMessage (file-private impl) and return Approved(msg, report)
  On BLOCK: return Blocked(report). Nothing else leaves.
```

Decision is `PASS` only when there were no findings and step 6 changed nothing; otherwise `REPAIR` (a corrected `redactions[]` alone is a `REPAIR` with an empty violation set).

## 7. Definition of done

- `cd android && ./gradlew test assembleDebug` is green.
- Every file under `privacy-gate/vectors/` passes (`GateVectorTest` shows one test per vector).
- Fuzz and idempotence tests pass. Mutation sanity check performed and reverted.
- All enforcement tests pass; `bash privacy-gate/scripts/verify-merged-manifest.sh` passes after `assembleDebug`.
- No `android.*` imports in `privacy/` except `Wipe.kt` and the `SafeLog` sink.
- `git diff --stat` shows changes only in: `android/app/src/{main,test}/.../model|privacy`, `android/app/build.gradle.kts` (one test dependency, plus optional assets sourceSet), `privacy-gate/`, `.github/`, `README.md`, `CONTRIBUTING.md`, `docs/README.md`.
- `privacy-gate/DECISIONS.md` and `OVERLAY_CHECKLIST.md` exist.

## 8. Final report (print this at the end)

1. Files created/changed (grouped).
2. Test results: number of tests, vectors passed, fuzz count, the exact commands run.
3. Mutation sanity check results.
4. Decisions and deviations (point to `DECISIONS.md`).
5. Known gaps and false-positive risks you noticed.
6. What the overlay/capture/pipeline owners must do to plug in (three lines max).

## 9. Out of scope

Scoring, risk levels, the dashboard, multi-language UI strings, the overlay/capture/OCR implementation, the web app, Kannada OCR support, and any schema change. Flag these in `DECISIONS.md` if you find problems, but do not build them.
