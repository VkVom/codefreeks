import type { NextRequest } from "next/server";
import { clientIp, jsonError, jsonOk } from "@/lib/http";
import { rateLimit } from "@/lib/ratelimit";
import { deleteScanRecord, getScanRecord } from "@/lib/scans";
import { scanIdSchema } from "@/lib/validation";

export const dynamic = "force-dynamic";

type Params = { params: Promise<{ id: string }> };

export async function GET(request: NextRequest, { params }: Params): Promise<Response> {
  const rl = rateLimit(`scans:get:${clientIp(request)}`, 60, 60_000);
  if (!rl.ok) {
    return jsonError("rate_limited", "Too many requests, try again shortly.", 429, {
      "Retry-After": String(Math.ceil(rl.retryAfterMs / 1000)),
    });
  }

  const { id } = await params;
  if (!scanIdSchema.safeParse(id).success) {
    return jsonError("bad_request", "Invalid scan id.", 400);
  }

  const record = await getScanRecord(id);
  if (!record) {
    return jsonError("not_found", "Scan not found or expired.", 404);
  }

  return jsonOk({
    id: record.id,
    createdAt: record.createdAt.toISOString(),
    expiresAt: record.expiresAt.toISOString(),
    schemaVersion: record.schemaVersion,
    uiLanguage: record.uiLanguage,
    message: record.message,
    result: record.result,
  });
}

export async function DELETE(request: NextRequest, { params }: Params): Promise<Response> {
  const rl = rateLimit(`scans:delete:${clientIp(request)}`, 30, 60_000);
  if (!rl.ok) {
    return jsonError("rate_limited", "Too many requests, try again shortly.", 429, {
      "Retry-After": String(Math.ceil(rl.retryAfterMs / 1000)),
    });
  }

  const { id } = await params;
  if (!scanIdSchema.safeParse(id).success) {
    return jsonError("bad_request", "Invalid scan id.", 400);
  }

  const existed = await deleteScanRecord(id);
  if (!existed) {
    return jsonError("not_found", "Scan not found or expired.", 404);
  }
  return jsonOk({ ok: true });
}
