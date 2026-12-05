import { NextRequest, NextResponse } from "next/server";

export const MAX_JSON_BYTES = 64 * 1024;

export interface ApiErrorBody {
  error: {
    code: string;
    message: string;
  };
}

export function jsonError(code: string, message: string, status: number, headers?: HeadersInit): NextResponse {
  const body: ApiErrorBody = { error: { code, message } };
  return NextResponse.json(body, {
    status,
    headers: { "Cache-Control": "no-store", ...headers },
  });
}

export function jsonOk(data: unknown, status = 200): NextResponse {
  return NextResponse.json(data, {
    status,
    headers: { "Cache-Control": "no-store" },
  });
}

export function clientIp(request: NextRequest): string {
  const forwarded = request.headers.get("x-forwarded-for");
  if (forwarded) {
    const first = forwarded.split(",")[0]?.trim();
    if (first) return first;
  }
  return "local";
}

/** Reads and parses a JSON body with a hard size cap. Returns undefined on failure. */
export async function readJsonBody(request: NextRequest): Promise<unknown | undefined> {
  const declared = Number(request.headers.get("content-length") ?? "0");
  if (Number.isFinite(declared) && declared > MAX_JSON_BYTES) return undefined;
  let text: string;
  try {
    text = await request.text();
  } catch {
    return undefined;
  }
  if (text.length > MAX_JSON_BYTES) return undefined;
  try {
    return JSON.parse(text) as unknown;
  } catch {
    return undefined;
  }
}
