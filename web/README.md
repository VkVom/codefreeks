# Scam Message Checker — Web

Privacy-first web app: paste a suspicious SMS / WhatsApp message and get a
risk band (low / moderate / high) with language-neutral reasons, redacted
evidence, and a shareable, expiring dashboard record. Part of the Codefreeks
hackathon monorepo (the `android/` project and the `contract/` schema are
untouched; stored payloads keep `schemaVersion: 1`).

## Stack

- Next.js 16 (App Router, Turbopack), React 19, TypeScript
- Tailwind CSS 4, Zod 4, next-intl 4 (locales: `en`, `hi`, `kn`; `en` default)
- Prisma 7 + SQLite (better-sqlite3 driver adapter), Vitest 5
- Rule engine in `src/engine/` (pure, dependency-free, fully unit-tested)

## Commands (run from `web/`)

```bash
npm ci                  # installs deps, runs prisma generate (postinstall)
npm run dev             # dev server
npm run typecheck       # tsc --noEmit
npm run lint            # eslint .
npm test                 # vitest: unit + corpus evaluation (119 tests)
npm run build           # production build
npm run test:smoke      # boots the built server and exercises the HTTP API (27 checks)
npx prisma migrate deploy   # create/apply the SQLite schema (or: npm run db:push)
```

`web/PLACEHOLDER.md` is intentionally kept: CI verifies the reserved web
area exists.

## How analysis works

1. **Redact first (client)** — `redactText()` runs in the browser; OTPs, card
   numbers, passwords, links etc. become placeholders *before* anything is sent.
2. **Re-redact (server)** — the API never trusts the client: received text is
   redacted and canonicalised again, then analysed. Nothing is logged, nothing
   is stored on the analyze path.
3. **Score** — features split into *sender/URL* (`sourceScore`) and *message
   content* (`messageScore`). Families: asksForSecrets 40, remoteAccess 40,
   prize 25, jobScam 25, threat 20, kyc 20, paymentPressure 20, authority 20,
   secrecy 15, urgency 15, unknownCta 10; diminishing-returns accumulation per
   side.
4. **Combine** — noisy-OR: `R = 1 − (1 − S)(1 − M)`; bands: <25 low,
   25–59 moderate, ≥60 high. Defensive override floors (secrets → moderate,
   secrets + lookalike → high) are applied as safety nets.
5. **Explain** — each hit returns a language-neutral code + message quote;
   the UI renders it via `result.ruleName.*` / `result.clueName.*` message keys.

Confidence is reported separately from risk (short texts, missing sender,
mixed scripts, many placeholders reduce it).

## Safety rules enforced (and tested)

- Never claims certainty or "safe" — low band text says it is *not proof*.
- A bare `[OTP]` placeholder is never treated as evidence.
- Genuine "do not share this OTP with anyone" does **not** trigger
  asksForSecrets or secrecy (negation guards in `src/lib/redaction/`).
- Links are parsed, never fetched or opened.
- No raw-message logging anywhere on the server.

## API (all JSON, Zod-validated, rate-limited, `no-store` + `noindex`)

| Route | Purpose | Limit |
| --- | --- | --- |
| `GET /api/health` | liveness (unthrottled) | — |
| `POST /api/v1/analyze-text` | redact → analyse (nothing stored) | 30/min, text ≤ 5000 chars |
| `POST /api/v1/scans` | save redacted record + result, returns id | 10/min |
| `GET /api/v1/scans/:id` | fetch record | 60/min |
| `DELETE /api/v1/scans/:id` | delete record | 30/min |

Body cap 64 KB. Rate limits are in-memory (single instance — documented
limitation). Scan ids are 24 random bytes (base64url) and act as the access
key; records hold **redacted text only** and expire after 24 h (cleanup on
each write).

## Pages

- `/{,hi,kn}` — landing page + analyzer (server re-redacts; shows "N values
  hidden" preview first).
- `/dashboard/[id]` — saved record: copy share link, delete, full result.
- `/s/[id]` — locale-aware (`NEXT_LOCALE` cookie) share view, `noindex`.
- `robots`/`X-Robots-Tag`: app pages are indexable except `/s` and all `/api`.

## Verified official channels (for escalation UI)

1930 (NCRP financial-fraud helpline), cybercrime.gov.in (NCRP + Report
Suspect), Sanchar Saathi/Chakshu (`sancharsaathi.gov.in/sfc`), RBI CMS
(`cms.rbi.org.in`, 14448), NPCI UPI complaint portal.

## Layout

```
src/engine/          rule engine (types, brands, source, message, combine,
                     confidence, explanation, analyze)
src/lib/             contract, redaction (+ url helpers), scans, ratelimit,
                     http, validation, prisma
src/app/api/v1/      analyze-text, scans, scans/[id], health
src/app/[locale]/    locale layout, landing page, dashboard/[id]
src/app/s/           share page (second root layout, noindex)
src/i18n/ src/proxy.ts   next-intl routing/request/navigation + proxy
messages/            en, hi, kn
tests/               engine + redaction leak tests + corpus evaluation
scripts/smoke.mjs    HTTP smoke test against the built server
```
