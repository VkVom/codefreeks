import type { NextRequest } from "next/server";
import createMiddleware from "next-intl/middleware";
import { routing } from "./i18n/routing";

const handleI18n = createMiddleware(routing);

export default function proxy(request: NextRequest): Response | Promise<Response> {
  return handleI18n(request);
}

export const config = {
  // Locale-aware pages only; API routes stay outside the locale prefix.
  matcher: ["/((?!api|s|_next|_vercel|.*\\..*).*)"],
};
