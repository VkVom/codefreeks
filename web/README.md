# Scamly server and dashboard

The Scamly server validates and re-redacts the Android v1 message contract, runs the rules-based risk engine, stores redacted records for 24 hours, and returns the analysis to the phone. The web app is a read-only live dashboard; it has no message paste/analyze flow.

## Stack

- Next.js 16 App Router, React 19, TypeScript, Tailwind CSS 4, next-intl.
- Rule engine in `src/engine/`.
- Prisma 7 with PostgreSQL.

## Run locally

Requires Node.js 22+ and npm, plus a PostgreSQL database.

```powershell
npm ci
Copy-Item .env.example .env
```

Set strong, separate values for `SCAMLY_MOBILE_API_KEY` and `SCAMLY_DASHBOARD_API_KEY` in `.env`. Create keys with Node:

```powershell
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

To enable optional AI explanations, add a Groq API key as `GROQ_API_KEY`. Keep this key on the server only. `GROQ_MODEL` defaults to `openai/gpt-oss-20b`. In the Groq console, enable Zero Data Retention if available for your account. The AI endpoint is called only after a user taps the explanation button; Scamly sends the stored redacted text and rule signals, and does not save the generated reply.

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
| `POST /api/v1/scans` | Accept a redacted v1 payload, analyse and store it, return the analysis | `Bearer SCAMLY_MOBILE_API_KEY` |
| `GET /api/v1/scans` | Return recent unexpired records for the live web dashboard | `Bearer SCAMLY_DASHBOARD_API_KEY` |
| `GET /api/v1/scans/:id` | Read an individual expiring result by its unguessable id | id acts as access key |
| `DELETE /api/v1/scans/:id` | Delete an individual record | id acts as access key |
| `POST /api/v1/scans/:id/explanation` | Request a plain-language AI summary and safe next steps for an existing scan | `Bearer SCAMLY_MOBILE_API_KEY` or `Bearer SCAMLY_DASHBOARD_API_KEY` |

All scan records contain the redacted message and server analysis only. They expire after 24 hours. The ingest route re-redacts client data and computes analysis on the server; it never trusts a client-supplied result. The dashboard polls the authenticated list endpoint every five seconds. The scan-id detail link remains shareable until its record expires.

The rate limiter is in-memory and intended for a single server instance. Use HTTPS and a persistent database for deployment. The Android release build rejects cleartext HTTP.

## Render deployment

The repository-root `render.yaml` defines a free Render web service and PostgreSQL database. In Render, create a new Blueprint from this GitHub repository and select the `integration/all` branch. The Blueprint generates separate mobile and dashboard API keys and runs Prisma migrations during the build. To enable AI, add `GROQ_API_KEY` in the Render service's Environment settings; never put the Groq key in Android or browser configuration. Copy the deployed HTTPS service URL into the Scamly app's server settings. Free Render Postgres is intended for demos and expires after 30 days; export or upgrade before then if records must be retained.

## Analysis

The rules engine scores sender/URL clues and message-content signals separately, combines the scores, applies safety floors, and reports confidence and reasons. Risk bands are low, moderate, and high; a low result is not proof that a message is genuine.
