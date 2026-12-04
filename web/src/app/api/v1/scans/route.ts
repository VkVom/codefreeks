import type { NextRequest } from "next/server";
import { analyzeRedactedMessage } from "@/engine/analyze";
import { canonicalizeRedactedMessage } from "@/lib/redaction";
import { clientIp, jsonError, jsonOk, readJsonBody } from "@/lib/http";
import { rateLimit } from "@/lib/ratelimit";
import { createScanRecord } from "@/lib/scans";
import { createScanInputSchema } from "@/lib/validation";

export const dynamic = "force-dynamic";

/**
 * Stores a scan. The server re-redacts and re-analyses — a client-sent
 * "result" field would never be trusted. Record holds redacted data only
 * and expires after 24h.
 */
export async function POST(request: NextRequest): Promise<Response> {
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
    { id: record.id, createdAt: record.createdAt.toISOString(), expiresAt: record.expiresAt.toISOString(), schemaVersion: message.schemaVersion },
    201,
  );
}
