import type { NextRequest } from "next/server";
import { analyzeRedactedMessage } from "@/engine/analyze";
import { canonicalizeRedactedMessage } from "@/lib/redaction";
import { clientIp, jsonError, jsonOk, readJsonBody } from "@/lib/http";
import { rateLimit } from "@/lib/ratelimit";
import { createScanRecord, getRecentScanRecords } from "@/lib/scans";
import { createScanInputSchema } from "@/lib/validation";
import { requireApiKey } from "@/lib/auth";

export const dynamic = "force-dynamic";

/** Recent scans are visible only to the paired dashboard. */
export async function GET(request: NextRequest): Promise<Response> {
  const auth = requireApiKey(request, "SCAMLY_DASHBOARD_API_KEY");
  if (!auth.ok) return auth.response;

  const rl = rateLimit(`scans:list:${clientIp(request)}`, 60, 60_000);
  if (!rl.ok) {
    return jsonError("rate_limited", "Too many requests, try again shortly.", 429, {
      "Retry-After": String(Math.ceil(rl.retryAfterMs / 1000)),
    });
  }
  const records = await getRecentScanRecords(30);
  return jsonOk({ scans: records.map((record) => ({
    id: record.id,
    createdAt: record.createdAt.toISOString(),
    expiresAt: record.expiresAt.toISOString(),
    message: record.message,
    result: record.result,
  })) });
}

/**
 * Stores a scan. The server re-redacts and re-analyses — a client-sent
 * "result" field would never be trusted. Record holds redacted data only
 * and expires after 24h.
 */
export async function POST(request: NextRequest): Promise<Response> {
  const auth = requireApiKey(request, "SCAMLY_MOBILE_API_KEY");
  if (!auth.ok) return auth.response;
  const rl = rateLimit(`scans:create:${clientIp(request)}`, 10, 60_000);
  if (!rl.ok) {
    return jsonError("rate_limited", "Too many requests, try again shortly.", 429, {
      "Retry-After": String(Math.ceil(rl.retryAfterMs / 1000)),
    });
  }

  const body = await readJsonBody(request);
  if (body === undefined) {
    return jsonError("bad_request", "Invalid or oversized JSON body.", 400);
  }

  const parsed = createScanInputSchema.safeParse(body);
  if (!parsed.success) {
    return jsonError("bad_request", "Request failed validation.", 400);
  }

  const message = canonicalizeRedactedMessage(parsed.data.message);
  const result = analyzeRedactedMessage(message);
  const record = await createScanRecord({
    message,
    result,
    uiLanguage: parsed.data.uiLanguage ?? "en",
  });

  return jsonOk(
    { id: record.id, createdAt: record.createdAt.toISOString(), expiresAt: record.expiresAt.toISOString(), schemaVersion: message.schemaVersion, message, result },
    201,
  );
}
