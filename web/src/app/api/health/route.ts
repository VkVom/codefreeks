import { jsonOk } from "@/lib/http";

export const dynamic = "force-dynamic";

export function GET(): Response {
  return jsonOk({
    status: "ok",
    schemaVersion: 1,
    time: new Date().toISOString(),
  });
}
