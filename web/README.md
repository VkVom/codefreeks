# Scamly server and dashboard

The Scamly server validates and re-redacts the Android v1 message contract, runs the rules-based risk engine, and returns the analysis to the phone. For this demo, scan contents and results stay in server process memory for at most 15 minutes (or until a restart). They are not written to PostgreSQL. The web app has no message paste/analyze flow or public scan-sharing links; the dashboard can view and delete its temporary scans.

## Stack

- Next.js 16 App Router, React 19, TypeScript, Tailwind CSS 4, next-intl.
- Rule engine in `src/engine/`.
- Prisma 7 and PostgreSQL remain configured for the one-time cleanup migration, but the scan request path no longer writes to the database.

## Run locally

Requires Node.js 22+ and npm. A PostgreSQL database is needed only when applying the database migrations; scan requests run without database storage.

```powershell
npm ci
Copy-Item .env.example .env
```

Set strong, separate values for `SCAMLY_MOBILE_API_KEY` and `SCAMLY_DASHBOARD_API_KEY` in `.env`. Create keys with Node:

```powershell
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

To enable optional AI explanations, add a Groq API key as `GROQ_API_KEY`. Keep this key on the server only. `GROQ_MODEL` defaults to `openai/gpt-oss-20b`. In the Groq console, enable Zero Data Retention if available for your account. The AI endpoint is called only after a user taps the explanation button; Scamly sends the in-memory redacted text and rule signals, and does not save the generated reply.

Set `DATABASE_URL` to your PostgreSQL connection string. Initialize the database and start the server:

```powershell
npx prisma migrate deploy
npm run dev -- --hostname 0.0.0.0
```

Enter the computer's LAN URL and mobile key in Scamly on the phone. Open the web app, enter the dashboard key, and keep the devices on the same trusted network. HTTP is allowed only in the Android debug build for local development; release builds require HTTPS.

## API

| Method and path | Purpose | Authorization |
| --- | --- | --- |
| `GET /api/health` | Liveness check | none |
| `POST /api/v1/scans` | Accept a redacted v1 payload, analyse it in memory, and return the analysis | `Bearer SCAMLY_MOBILE_API_KEY` |
| `GET /api/v1/scans` | Return recent in-memory records for the live web dashboard | `Bearer SCAMLY_DASHBOARD_API_KEY` |
| `DELETE /api/v1/scans/:id` | Delete an individual in-memory record | `Bearer SCAMLY_DASHBOARD_API_KEY` |
| `POST /api/v1/scans/:id/explanation` | Request a plain-language AI summary and safe next steps for an existing scan | `Bearer SCAMLY_MOBILE_API_KEY` or `Bearer SCAMLY_DASHBOARD_API_KEY` |

Scan data exists only in the server process memory, with a 15-minute lifetime and a 500-record cap. A process restart or deploy clears it sooner. The ingest route re-redacts client data and computes analysis on the server; it never trusts a client-supplied result. The dashboard polls the authenticated list endpoint every five seconds and expands results inline. Scan IDs are used only in authenticated API requests; there are no public share pages or scan-detail URLs.

Both scan cache and rate limiter are in-memory and intended for this single-instance demo. Do not scale the web service to multiple instances without replacing them with a shared store. In-memory scan contents disappear on restart. The Android release build rejects cleartext HTTP.

## Render deployment

The repository-root `render.yaml` defines a free Render web service and PostgreSQL database. In Render, create a new Blueprint from this GitHub repository and select the `integration/all` branch. The Blueprint generates separate mobile and dashboard API keys and runs Prisma migrations during the build. A one-time migration clears scan rows written by the previous database-backed version; current scan requests do not write scan data to PostgreSQL. To enable AI, add `GROQ_API_KEY` in the Render service's Environment settings; never put the Groq key in Android or browser configuration. Copy the deployed HTTPS service URL into the Scamly app's server settings. The PostgreSQL resource remains provisioned for the demo, but the application does not use it for scan storage.

## Analysis

The rules engine scores sender/URL clues and message-content signals separately, combines the scores, applies safety floors, and reports confidence and reasons. Risk bands are low, moderate, and high; a low result is not proof that a message is genuine.
