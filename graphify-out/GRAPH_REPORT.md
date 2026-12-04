# Graph Report - codefreaks  (2026-12-04)

## Corpus Check
- 63 files · ~16,631 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 21 file(s) not represented in the graph (top: (none) 10, .xml 7, .properties 2)

## Summary
- 565 nodes · 1162 edges · 30 communities (14 shown, 16 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 9 edges (avg confidence: 0.93)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5afd7db3`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .split
- OverlayService.kt
- .detect
- MainActivity
- OverlayService
- CaptureService
- ScreenCapturer
- RedactionType
- .process
- CaptureSampleActivity
- RedactedMessage
- CaptureDebugActivity.kt
- OverlayPositionPolicy
- GrantState
- .onScan
- RedactionAndroidCompatibilityTest.kt
- Test
- pull_request_template.md
- .protect
- Codefreaks
- Keywords.kt
- vectors/README.md
- CONTRIBUTING.md
- PLACEHOLDER.md
- BlankFramePolicy
- OcrBlock

## God Nodes (most connected - your core abstractions)
1. `OverlayService` - 39 edges
2. `MainActivity` - 28 edges
3. `ScreenCapturer` - 26 edges
4. `CaptureService` - 25 edges
5. `RedactionType` - 18 edges
6. `CaptureOutcome` - 14 edges
7. `OcrBlock` - 14 edges
8. `RedactionEngineTest` - 14 edges
9. `RedactedMessage` - 13 edges
10. `ResultReceiver` - 13 edges

## Surprising Connections (you probably didn't know these)
- `Shared JSON contract` --references--> `ResultSender`  [INFERRED]
  contract/README.md → android/app/src/main/java/com/derne/scamchecker/pipeline/ResultSender.kt
- `Field rules` --references--> `ResultSender`  [INFERRED]
  docs/contract.md → android/app/src/main/java/com/derne/scamchecker/pipeline/ResultSender.kt
- `Fixture run` --references--> `SyntheticSampleRunTest`  [INFERRED]
  docs/step-7-synthetic-validation.md → android/app/src/test/java/com/derne/scamchecker/pipeline/SyntheticSampleRunTest.kt
- `Android app` --references--> `RedactedMessageJson`  [INFERRED]
  android/README.md → android/app/src/main/java/com/derne/scamchecker/pipeline/RedactedMessageJson.kt
- `Android app` --references--> `ResultSender`  [INFERRED]
  android/README.md → android/app/src/main/java/com/derne/scamchecker/pipeline/ResultSender.kt

## Import Cycles
- None detected.

## Communities (30 total, 16 thin omitted)

### Community 2 - ".detect"
Cohesion: 0.19
Nodes (5): ScreenProtectionTextPolicy, ScriptDetection, ScriptDetector, ScreenProtectionTextPolicyTest, ScriptDetectorTest

### Community 4 - "OverlayService"
Cohesion: 0.13
Nodes (4): CrossGlyphView, OverlayRoot, OverlayService, ScanGlyphView

### Community 5 - "CaptureService"
Cohesion: 0.10
Nodes (13): CaptureOutcome, CAPTURE_BLOCKED, CAPTURE_ERROR, CAPTURE_TIMEOUT, NO_TEXT_FOUND, OCR_COMPLETE, OCR_ERROR, SESSION_ENDED (+5 more)

### Community 6 - "ScreenCapturer"
Cohesion: 0.13
Nodes (7): Blocked, Captured, Failed, FrameCaptureResult, Insets, ScreenCapturer, TimedOut

### Community 7 - "RedactionType"
Cohesion: 0.10
Nodes (17): Redaction, RedactionType, AADHAAR, ACCOUNT_NO, CARD_NO, CVV, ID_NUMBER, OTP (+9 more)

### Community 8 - ".process"
Cohesion: 0.12
Nodes (7): TimePhrases, RedactionResult, RedactionEngine, TextNormalizer, Case, RedactionEngineTest, TextNormalizerTest

### Community 10 - "RedactedMessage"
Cohesion: 0.10
Nodes (15): SplitScreenText, ReceivedAtHint, RedactedMessage, RedactedMessageJson, NoOpResultSender, ResultSender, RedactedMessageJsonTest, Android app (+7 more)

### Community 12 - "OverlayPositionPolicy"
Cohesion: 0.17
Nodes (8): Anchor, Edge, LEFT, RIGHT, FloatingControlPolicy, OverlayPositionPolicy, Position, FloatingControlPolicyTest

### Community 13 - "GrantState"
Cohesion: 0.22
Nodes (7): GrantState, ACTION_REQUIRED, GRANTED, NOT_REQUIRED, PermissionPolicy, PermissionSnapshot, PermissionPolicyTest

### Community 14 - ".onScan"
Cohesion: 0.36
Nodes (3): CaptureSessionPolicy, RequestConsent, CaptureSessionPolicyTest

### Community 17 - "pull_request_template.md"
Cohesion: 0.40
Nodes (4): Contract impact, Privacy check, Summary, Verification

### Community 19 - ".protect"
Cohesion: 0.20
Nodes (9): EntityProtector, ExtractedField, EMAILS, PHONES, UPI_IDS, URLS, ProtectedText, ProtectionState (+1 more)

### Community 30 - "BlankFramePolicy"
Cohesion: 0.14
Nodes (6): BlankFrameDetector, BlankFramePolicy, CaptureCropPolicy, CropRect, FreshFramePolicy, CapturePolicyTest

### Community 31 - "OcrBlock"
Cohesion: 0.06
Nodes (14): SyntheticSample, SyntheticSampleSet, Box, OcrBlock, MlKitOcrEngine, OcrEngine, OcrResult, ScanPipeline (+6 more)

## Knowledge Gaps
- **27 isolated node(s):** `CAPTURE_BLOCKED`, `CAPTURE_TIMEOUT`, `CAPTURE_ERROR`, `OCR_COMPLETE`, `NO_TEXT_FOUND` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 100 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **16 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `OverlayService` connect `OverlayService` to `OverlayService.kt`, `MainActivity`?**
  _High betweenness centrality (0.230) - this node is a cross-community bridge._
- **What connects `CAPTURE_BLOCKED`, `CAPTURE_TIMEOUT`, `CAPTURE_ERROR` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `OverlayService.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06207482993197279 - nodes in this community are weakly interconnected._
- **Why does `RedactedMessage` connect `RedactedMessage` to `.protect`, `RedactionType`, `OcrBlock`?**
  _High betweenness centrality (0.145) - this node is a cross-community bridge._
- **Should `MainActivity` be split into smaller, more focused modules?**
  _Cohesion score 0.09098639455782313 - nodes in this community are weakly interconnected._
- **Why does `ScanPipeline` connect `OcrBlock` to `OverlayService.kt`?**
  _High betweenness centrality (0.136) - this node is a cross-community bridge._
- **Should `OverlayService` be split into smaller, more focused modules?**
  _Cohesion score 0.12564102564102564 - nodes in this community are weakly interconnected._