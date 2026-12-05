# Scamly

Scamly scans messages on Android, sends a redacted message contract to the Scamly server for risk analysis, and shows the result in both the mobile app and web dashboard.

## Repository layout

- `android/` — Android capture, on-device OCR and redaction, server transport, and mobile result view.
- `web/` — Next.js server/API, rules-based analysis engine, expiring scan store, and read-only live dashboard.
- `contract/` — versioned redacted-message schema shared by Android and server.
- `docs/` — privacy contract and implementation notes.

## Data flow

1. The person scans a visible WhatsApp or other message on the phone.
2. Android captures a frame in memory, extracts text with on-device OCR, and redacts credentials locally.
3. Scamly sends only the redacted v1 contract over HTTPS to `POST /api/v1/scans`.
4. The server validates and redacts the message again, runs its risk rules, stores the redacted contract and result for 24 hours, and returns the analysis.
5. Android displays the result. The web dashboard polls the authenticated scan feed and displays the same result. The web UI has no message-entry or analyze control.
6. If the person asks for an AI explanation, the server sends the already-redacted message and rule signals to Groq. The rule-based risk result remains unchanged; the AI reply is not added to the saved scan record.

Screenshots and raw OCR are not sent to the server. The submitted redacted text can still contain personal details unrelated to credential redaction; configure and use a server you trust.
The AI explanation is optional and sends the redacted message to Groq only after the person requests it. Groq is a separate service; review its current retention controls before enabling it for real messages.

See [`android/README.md`](android/README.md) and [`web/README.md`](web/README.md) for setup.
