import { defineRouting } from "next-intl/routing";

export const routing = defineRouting({
  locales: ["en", "hi", "kn"],
  defaultLocale: "en",
  localePrefix: "as-needed",
});

export type Locale = (typeof routing.locales)[number];

/** Fallback when the cookie/locale is missing or unsupported. */
export function resolveLocale(raw: string | undefined | null): Locale {
  if (raw && (routing.locales as readonly string[]).includes(raw)) {
    return raw as Locale;
  }
  const base = raw?.split("-")[0];
  if (base && (routing.locales as readonly string[]).includes(base)) {
    return base as Locale;
  }
  return routing.defaultLocale;
}
