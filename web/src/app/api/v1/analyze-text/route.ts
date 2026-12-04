import type { NextRequest } from "next/server";
import { analyzeRedactedMessage } from "@/engine/analyze";
import { buildRedactedMessageFromText } from "@/lib/redaction";
import { clientIp, jsonError, jsonOk, readJsonBody } from "@/lib/http";
import { rateLimit } from "@/lib/ratelimit";
import { analyzeTextInputSchema } from "@/lib/validation";

export const dynamic = "force-dynamic";

/**
 * Paste-flow analysis: the client sends text (already redacted in the
 * browser in the normal flow); the server redacts again before analysing.
 * Nothing is stored and nothing is logged.
 */
export async function POST(request: NextRequest): Promise<Response> {
  const rl = rateLimit(`analyze-text:${clientIp(request)}`, 30, 60_000);
  if (!rl.ok) {
    return jsonError("rate_limited", "Too many requests, try again shortly.", 429, {
      "Retry-After": String(Math.ceil(rl.retryAfterMs / 1000)),
    });
  }

  const body = await readJsonBody(request);
  if (body === undefined) {
    return jsonError("bad_request", "Invalid or oversized JSON body.", 400);
  }

  const parsed = analyzeTextInputSchema.safeParse(body);
  if (!parsed.success) {
    return jsonError("bad_request", "Request failed validation.", 400);
  }

  const message = buildRedactedMessageFromText(
    parsed.data.text,
    parsed.data.senderHint ?? null,
  );
  const result = analyzeRedactedMessage(message);

  return jsonOk({ message, result });
}
