import { URL_TOKEN_RE, extractHost, isPlausibleHost } from "./url";

export interface ExtractedEntities {
  urls: string[];
  phones: string[];
  upiIds: string[];
  emails: string[];
  mentionedTimes: string[];
}

const TIME_PHRASES = [
  // English
  /\btoday\b/gi,
  /\btonight\b/gi,
  /\btomorrow\b/gi,
  /\bwithin\s+(?:an?\s+)?(?:hour|hours|minutes?|days?)\b/gi,
  /\bby\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b/gi,
  /\bbefore\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b/gi,
  /\bnext\s+\d+\s+(?:hours?|days?)\b/gi,
  /\b\d+\s+hours?\b/gi,
  /\bimmediately\b/gi,
  /\basap\b/gi,
  /\bthis\s+(?:morning|afternoon|evening|week)\b/gi,
  // Hindi
  /आज/g,
  /कल/g,
  /अभी\s*तुरंत/g,
  /तुरंत/g,
  // Hinglish
  /\baaj\b/gi,
  /\bkal\b/gi,
  /\babhi\b/gi,
  // Kannada
  /ಇಂದು/g,
  /ನಾಳೆ/g,
];

const UPI_HANDLES = new Set([
  "ok",
  "ybl",
  "ibl",
  "paytm",
  "axl",
  "upi",
  "apl",
  "okaxis",
  "okhdfcbank",
  "okicici",
  "oksbi",
  "okkotak",
  "hdfcbank",
  "icici",
  "sbi",
  "kotak",
  "axis",
  "yesbank",
  "in",
  "pnp",
  "blwd",
  "jio",
  "payu",
  "razorpay",
  "freecharge",
  "mobikwik",
  "amazonpay",
  "okbiz",
  "okcanara",
  "okunion",
  "okboi",
  "okpnb",
]);

const EMAIL_RE = /[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}/gi;
const UPI_RE = /\b[a-z0-9.\-_]{2,64}@[a-z0-9]{2,20}\b/gi;
const TRAILING_JUNK = /[.,;:!?)\]}'"]+$/;

/**
 * Extracts analysis entities from already-redacted text. URLs are parsed
 * only (host/domain features) — never opened or fetched.
 */
export function extractEntities(text: string): ExtractedEntities {
  const urls: string[] = [];
  const seenUrls = new Set<string>();
  for (const raw of text.match(URL_TOKEN_RE) ?? []) {
    const trimmed = raw.replace(TRAILING_JUNK, "");
    const host = extractHost(trimmed);
    if (!host || !isPlausibleHost(host)) continue;
    if (!seenUrls.has(trimmed)) {
      seenUrls.add(trimmed);
      urls.push(trimmed);
    }
  }

  const emails: string[] = [];
  const seenEmails = new Set<string>();
  for (const m of text.match(EMAIL_RE) ?? []) {
    const e = m.toLowerCase();
    if (!seenEmails.has(e)) {
      seenEmails.add(e);
      emails.push(e);
    }
  }

  // UPI ids: search on a copy with emails removed so "support@sbi.co"
  // is never mistaken for an UPI handle.
  const textWithoutEmails = text.replace(EMAIL_RE, " ");
  const upiIds: string[] = [];
  const seenUpi = new Set<string>();
  for (const m of textWithoutEmails.match(UPI_RE) ?? []) {
    const at = m.lastIndexOf("@");
    if (at < 0) continue;
    const handle = m.slice(at + 1).toLowerCase();
    if (m.slice(0, at).includes(".")) continue; // contains a dot: not a UPI id
    if (!UPI_HANDLES.has(handle) && !handle.startsWith("ok")) continue;
    if (!seenUpi.has(m)) {
      seenUpi.add(m);
      upiIds.push(m);
    }
  }

  const phones: string[] = [];
  const seenPhones = new Set<string>();
  // Candidate scan tolerates spaces/dashes; validation decides what counts
  // as a phone number so long digit runs are not misreported.
  const CANDIDATE = /\+?\d(?:[ \t-]?\d){7,14}/g;
  const isValidPhone = (normalized: string): boolean =>
    /^\+\d{10,15}$/.test(normalized) ||
    /^00\d{10,15}$/.test(normalized) ||
    /^91[6-9]\d{9}$/.test(normalized) ||
    /^[6-9]\d{9}$/.test(normalized) ||
    /^0[6-9]\d{9}$/.test(normalized) ||
    /^1[86]\d{9}$/.test(normalized);
  for (const m of text.match(CANDIDATE) ?? []) {
    const normalized = m.replace(/[ \t-]/g, "");
    if (!isValidPhone(normalized)) continue;
    if (seenPhones.has(normalized)) continue;
    seenPhones.add(normalized);
    phones.push(m);
  }

  const mentionedTimes: string[] = [];
  const seenTimes = new Set<string>();
  for (const re of TIME_PHRASES) {
    for (const m of text.match(re) ?? []) {
      const phrase = m.trim();
      const key = phrase.toLowerCase();
      if (!phrase || seenTimes.has(key)) continue;
      seenTimes.add(key);
      mentionedTimes.push(phrase);
      if (mentionedTimes.length >= 10) break;
    }
    if (mentionedTimes.length >= 10) break;
  }

  return { urls, phones, upiIds, emails, mentionedTimes };
}
