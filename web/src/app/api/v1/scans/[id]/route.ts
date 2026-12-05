import type { NextRequest } from "next/server";
import { clientIp, jsonError, jsonOk } from "@/lib/http";
import { rateLimit } from "@/lib/ratelimit";
import { deleteScanRecord } from "@/lib/scans";
import { scanIdSchema } from "@/lib/validation";
import { requireApiKey } from "@/lib/auth";

export const dynamic = "force-dynamic";

type Params = { params: Promise<{ id: string }> };

export async function DELETE(request: NextRequest, { params }: Params): Promise<Response> {
  const auth = requireApiKey(request, "SCAMLY_DASHBOARD_API_KEY");
  if (!auth.ok) return auth.response;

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
