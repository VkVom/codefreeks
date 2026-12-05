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
4. The server validates and redacts the message again, runs its risk rules, keeps the redacted contract and result in process memory for at most 15 minutes, and returns the analysis. A server restart clears them sooner.
5. Android displays the result. The authenticated web dashboard polls the in-memory scan feed and expands results inline. Scan IDs are used only in authenticated API requests; there are no public or detail-page scan links.
6. If the person asks for an AI explanation, the server sends the in-memory redacted message and rule signals to Groq. The rule-based risk result remains unchanged; the AI reply is returned to the browser and is not persisted.

Screenshots and raw OCR are not sent to the server. The server does not write scan messages or results to PostgreSQL. Redacted text exists temporarily in server memory and can still contain personal details unrelated to credential redaction. The optional AI explanation sends that redacted text to Groq only after the person requests it; Groq is a separate service.

See [`android/README.md`](android/README.md) and [`web/README.md`](web/README.md) for setup.
