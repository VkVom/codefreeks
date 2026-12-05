import { timingSafeEqual } from "node:crypto";
import type { NextRequest } from "next/server";
import { jsonError } from "@/lib/http";

export type ApiAuthResult = { ok: true } | { ok: false; response: Response };

export function requireApiKey(request: NextRequest, envName: "SCAMLY_MOBILE_API_KEY" | "SCAMLY_DASHBOARD_API_KEY"): ApiAuthResult {
  const expected = process.env[envName];
  if (!expected) {
    return { ok: false, response: jsonError("service_unconfigured", "This Scamly service is not configured yet.", 503) };
  }

  const authorization = request.headers.get("authorization") ?? "";
  const provided = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  const expectedBytes = Buffer.from(expected);
  const providedBytes = Buffer.from(provided);
  const valid = expectedBytes.length === providedBytes.length && timingSafeEqual(expectedBytes, providedBytes);
  return valid
    ? { ok: true }
    : { ok: false, response: jsonError("unauthorized", "The API key is missing or invalid.", 401) };
}

export function requireAnyApiKey(
  request: NextRequest,
  envNames: readonly ("SCAMLY_MOBILE_API_KEY" | "SCAMLY_DASHBOARD_API_KEY")[],
): ApiAuthResult {
  const provided = request.headers.get("authorization")?.startsWith("Bearer ")
    ? request.headers.get("authorization")!.slice(7)
    : "";
  const providedBytes = Buffer.from(provided);
  let configured = false;
  let valid = false;

  for (const envName of envNames) {
    const expected = process.env[envName];
    if (!expected) continue;
    configured = true;
    const expectedBytes = Buffer.from(expected);
    valid ||= expectedBytes.length === providedBytes.length && timingSafeEqual(expectedBytes, providedBytes);
  }

  if (!configured) {
    return { ok: false, response: jsonError("service_unconfigured", "This Scamly service is not configured yet.", 503) };
  }
  return valid
    ? { ok: true }
    : { ok: false, response: jsonError("unauthorized", "The API key is missing or invalid.", 401) };
}
