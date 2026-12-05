import type { RedactionType } from "@/lib/contract";

/**
 * Token matcher for URLs in free text: scheme'd, www-prefixed, or bare domains.
 * Intentionally permissive — parsing only, never fetching.
 */
export const URL_TOKEN_RE =
  /(?:https?:\/\/)[^\s<>"']+|(?:www\.)[a-z0-9-]+(?:\.[a-z0-9-]+)+(?:\/[^\s<>"']*)?|\b[a-z0-9-]+(?:\.[a-z0-9-]+){1,}(?:\/[^\s<>"']*)?/gi;

const SENSITIVE_QUERY_KEYS = new Set([
  "otp",
  "otppin",
  "pin",
  "pass",
  "passwd",
  "password",
  "pwd",
  "cvv",
  "cvv2",
  "cvc",
  "csc",
  "token",
  "auth",
  "authorization",
  "bearer",
  "secret",
  "api_key",
  "apikey",
  "key",
  "access_token",
  "session",
  "sessionid",
  "sid",
  "sig",
  "signature",
  "code",
  "verify_token",
  "verification",
  "answer",
  "secret_key",
  "private",
  "ref",
  "reference",
  "txn",
  "transaction",
  "upi",
  "account",
  "acct",
  "acc",
  "custid",
  "customer_id",
  "mobileno",
  "mobile",
  "phone",
]);

function typedPlaceholder(key: string): { placeholder: string; type: RedactionType | null } {
  const k = key.toLowerCase();
  if (k === "otp" || k === "otppin" || k === "verify_token") {
    return { placeholder: "[OTP]", type: "OTP" };
  }
  if (k === "pin") return { placeholder: "[PIN]", type: "PIN" };
  if (k === "cvv" || k === "cvv2" || k === "cvc" || k === "csc") {
    return { placeholder: "[CVV]", type: "CVV" };
  }
  if (k === "pass" || k === "passwd" || k === "password" || k === "pwd") {
    return { placeholder: "[PASSWORD]", type: "PASSWORD" };
  }
  return { placeholder: "[REDACTED]", type: null };
}

function isSensitiveKey(key: string): boolean {
  return SENSITIVE_QUERY_KEYS.has(key.toLowerCase());
}

/**
 * Extracts the raw hostname without IDNA parsing — `new URL()` throws on
 * some punycode hosts and rewrites number-shaped hosts (e.g. "000.00" →
 * "0.0.0.0"), both of which would corrupt analysis input.
 */
export function extractHost(rawUrl: string): string | null {
  const withScheme = /^(https?:\/\/)/i.test(rawUrl) ? rawUrl : `http://${rawUrl}`;
  const m = /^[a-z][a-z0-9+.-]*:\/\/([^/?#]+)/i.exec(withScheme);
  if (!m) return null;
  const authority = m[1];
  const at = authority.lastIndexOf("@");
  const hostPort = at >= 0 ? authority.slice(at + 1) : authority;
  return hostPort.startsWith("[") ? hostPort : hostPort.split(":")[0];
}

/** All-numeric dotted strings are only valid as a full IPv4 address. */
export function isPlausibleHost(host: string): boolean {
  if (!host || !host.includes(".") || host.endsWith(".")) return false;
  const labels = host.split(".");
  if (labels.every((l) => /^\d+$/.test(l))) {
    return labels.length === 4 && labels.every((l) => Number(l) <= 255);
  }
  return !/^\d+$/.test(labels[labels.length - 1]);
}

function looksLikeToken(rawValue: string): boolean {
  let decoded = rawValue;
  try {
    decoded = decodeURIComponent(rawValue);
  } catch {
    // malformed percent-encoding still counts as opaque data
  }
  if (decoded.length < 16) return false;
  if (/\s/.test(decoded)) return false;
  return /[A-Za-z]/.test(decoded) && /[\dA-Za-z]/.test(decoded);
}

/**
 * Masks userinfo and sensitive query values in a single URL token.
 * Scheme, host, path and non-sensitive query keys are preserved so the
 * analyser can still judge the source. Never opens or fetches the URL.
 */
export function maskUrlToken(
  token: string,
  counts: Partial<Record<RedactionType, number>>,
): string {
  const rawHost = extractHost(token);
  if (!rawHost || !isPlausibleHost(rawHost)) return token;

  const schemeMatch = /^(https?:\/\/)/i.exec(token);
  const hasScheme = !!schemeMatch;
  const parseTarget = hasScheme ? token : `http://${token}`;

  let parsed: URL;
  try {
    parsed = new URL(parseTarget);
  } catch {
    return token;
  }
  if (!parsed.hostname) return token;

  let out = hasScheme ? token.slice(0, schemeMatch![0].length) : "";
  if (parsed.username || parsed.password) {
    out += "[REDACTED]@";
  }
  out += parsed.host;
  // Preserve whether the original token carried a path; never append a
  // bare "/" that would rewrite plain domains like "example.com".
  const schemeless = hasScheme ? token.slice(schemeMatch![0].length) : token;
  const pathStart = schemeless.search(/[/?#]/);
  if (pathStart >= 0) {
    out += parsed.pathname;
  }

  const rawSearch = parsed.search.startsWith("?")
    ? parsed.search.slice(1)
    : parsed.search;
  if (rawSearch) {
    const maskedPairs = rawSearch.split("&").map((pair) => {
      if (!pair) return pair;
      const eq = pair.indexOf("=");
      if (eq < 0) return pair;
      const key = pair.slice(0, eq);
      const rawValue = pair.slice(eq + 1);
      if (!isSensitiveKey(key) && !looksLikeToken(rawValue)) return pair;
      const { placeholder, type } = typedPlaceholder(key);
      if (type) {
        counts[type] = (counts[type] ?? 0) + 1;
      }
      return `${key}=${placeholder}`;
    });
    out += `?${maskedPairs.join("&")}`;
  }
  out += parsed.hash;
  return out;
}

/** Masks every URL token found in free text. */
export function maskUrlsInText(
  text: string,
  counts: Partial<Record<RedactionType, number>>,
): string {
  return text.replace(URL_TOKEN_RE, (token) => maskUrlToken(token, counts));
}
