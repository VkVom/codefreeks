import type { RedactionType } from "@/lib/contract";
import { REDACTION_TYPES } from "@/lib/contract";
import { maskUrlsInText } from "./url";

export interface RedactResult {
  text: string;
  redactions: { type: RedactionType; count: number }[];
  counts: Partial<Record<RedactionType, number>>;
}

function bump(counts: Partial<Record<RedactionType, number>>, type: RedactionType, n = 1) {
  counts[type] = (counts[type] ?? 0) + n;
}

function luhnValid(digits: string): boolean {
  if (!/^\d{13,19}$/.test(digits)) return false;
  let sum = 0;
  let alt = false;
  for (let i = digits.length - 1; i >= 0; i--) {
    let d = digits.charCodeAt(i) - 48;
    if (alt) {
      d *= 2;
      if (d > 9) d -= 9;
    }
    sum += d;
    alt = !alt;
  }
  return sum % 10 === 0;
}

/** True when a bare digit run should be kept because it looks like a phone number. */
function isPhoneLike(digits: string): boolean {
  if (/^[6-9]\d{9}$/.test(digits)) return true; // Indian mobile
  if (/^0[6-9]\d{9}$/.test(digits)) return true; // STD-prefixed mobile
  if (/^1[86]\d{9}$/.test(digits)) return true; // toll-free (1800/1860 style)
  return false;
}

const CURRENCY_CONTEXT = /(?:\b(?:rs\.?|inr|₹|rupees?)\s*)$/i;

// ASCII-only word edges: \b is ASCII-based, so Devanagari keywords like
// ओटीपी would never match with \b...\b.
const LEFT_EDGE = "(?<![A-Za-z0-9])";
const RIGHT_EDGE = "(?![A-Za-z0-9])";

/**
 * Redacts secrets from free text. Over-redacts when unsure (privacy first).
 * Runs purely on the string — no network access, no I/O.
 */
export function redactText(input: string): RedactResult {
  const counts: Partial<Record<RedactionType, number>> = {};
  let text = input.replace(/\u0000/g, "");

  // 1) URLs: mask userinfo and sensitive query values first so later rules
  //    do not double-process digits already inside a URL.
  text = maskUrlsInText(text, counts);

  // 2) Passwords
  text = text.replace(
    /\b(password|passwd|pwd|pass\s?word|पासवर्ड)\b(\s*(?:is|:|=|-)\s*|\s+)([^\s,;]{3,})/gi,
    (_m, keyword: string, sep: string) => {
      bump(counts, "PASSWORD");
      return `${keyword}${sep}[PASSWORD]`;
    },
  );

  // 3) CVV
  text = text.replace(
    /\b(cvv2?|cvc|csc|card\s+security\s+code|security\s+code)\s*(?:is|:|=|-)?\s*\d{3}\b/gi,
    (m) => {
      bump(counts, "CVV");
      return m.replace(/\d{3}/, "[CVV]");
    },
  );

  // 4) PIN (ATM/UPI PIN)
  text = text.replace(/\b(?:atm\s+)?(?:upi\s+)?pin\s*(?:is|:|=|-)?\s*\d{4,6}\b/gi, (m) => {
    bump(counts, "PIN");
    return m.replace(/\d{4,6}/, "[PIN]");
  });

  // 5) OTP — keyword-adjacent numbers only. A bare number is NOT an OTP.
  const otpKw =
    "otp|one[\\s-]?time\\s+password|verification\\s+code|auth(?:entication)?\\s+code|login\\s+code|access\\s+code|ओटीपी|ओ\\.टी\\.पी\\.";
  text = text.replace(
    new RegExp(`${LEFT_EDGE}(?:${otpKw})${RIGHT_EDGE}[^\\d]{0,15}(\\d{4,8})(?!\\d)`, "gi"),
    (m, digits: string) => {
      bump(counts, "OTP");
      return m.replace(digits, "[OTP]");
    },
  );
  text = text.replace(
    new RegExp(`(\\d{4,8})(?!\\d)\\s*(?:is\\s+)?(?:your\\s+)?(?:${otpKw})${RIGHT_EDGE}`, "gi"),
    (m, digits: string) => {
      bump(counts, "OTP");
      return m.replace(digits, "[OTP]");
    },
  );

  // 6) PAN (distinctive alphanumeric pattern)
  text = text.replace(/\b[a-z]{5}\d{4}[a-z]\b/gi, () => {
    bump(counts, "PAN");
    return "[PAN]";
  });

  // 7) Card numbers with keyword context (over-redact even if Luhn fails).
  //    Runs before the Aadhaar grouping rule so that spaced card numbers
  //    ("4111 1111 1111 1111") are not eaten by the 4-4-4 pattern.
  text = text.replace(
    /\b(card|credit\s*card|debit\s*card|atm\s*card)\b(\s*(?:no\.?|number|num|#)\s*)?(\s*[:#=]\s*|\s+)((?:\d[ \t-]?){13,19})/gi,
    (_m, kw: string, noPart: string, sep: string) => {
      bump(counts, "CARD_NO");
      return `${kw}${noPart ?? ""}${sep}[CARD_NO]`;
    },
  );

  // 8) Account numbers with keyword context
  text = text.replace(
    /\b(a\/c|ac|acc|acct|account|a\.\s*c\.|खाता)\b(\s*(?:no\.?|number|num|#)\s*)?(\s*[:#=]\s*|\s+)(\d{9,18})\b/gi,
    (_m, kw: string, noPart: string, sep: string) => {
      bump(counts, "ACCOUNT_NO");
      return `${kw}${noPart ?? ""}${sep}[ACCOUNT_NO]`;
    },
  );

  // 9) Reference / transaction identifiers
  text = text.replace(
    /\b(reference|ref|txn|transaction|order|booking|ticket|utr|invoice)\b(\s*(?:no\.?|number|num|id|#)\s*)?(\s*[:#=]\s*|\s+)(\d{6,20})\b/gi,
    (_m, kw: string, noPart: string, sep: string) => {
      bump(counts, "ID_NUMBER");
      return `${kw}${noPart ?? ""}${sep}[ID_NUMBER]`;
    },
  );

  // 10) Bare card-like numbers (Luhn validated, 13–19 digits)
  text = text.replace(/(?<![\d-])\d(?:[ \t-]?\d){12,18}(?![\d-])/g, (m) => {
    const digits = m.replace(/[ \t-]/g, "");
    if (luhnValid(digits)) {
      bump(counts, "CARD_NO");
      return "[CARD_NO]";
    }
    return m;
  });

  // 11) Aadhaar — grouped 4-4-4 always; ungrouped only with keyword context
  text = text.replace(/\b\d{4}[\s-]\d{4}[\s-]\d{4}\b/g, () => {
    bump(counts, "AADHAAR");
    return "[AADHAAR]";
  });
  text = text.replace(
    /\b(aadhaar|aadhar|आधार)\b([^0-9]{0,20})(\d{9,12})/gi,
    (_m, kw: string, mid: string) => {
      bump(counts, "AADHAAR");
      return `${kw}${mid}[AADHAAR]`;
    },
  );
  text = text.replace(
    /\b(\d{9,12})\b([^a-z0-9]{0,20}(?:is\s+)?(?:your\s+)?(?:aadhaar|aadhar|आधार))/gi,
    (_m, _digits: string, tail: string) => {
      bump(counts, "AADHAAR");
      return `[AADHAAR]${tail}`;
    },
  );

  // 12) Generic digit runs (>=6). Phone-shaped numbers survive so the source
  //     analyser can still see them; amounts after a currency marker survive
  //     because they are not secrets.
  text = text.replace(/(?<![\d\-+])\+?\d{6,19}(?![\d])/g, (m, offset: number, whole: string) => {
    const before = whole.slice(0, offset);
    if (m.startsWith("+")) {
      const digits = m.slice(1);
      if (digits.length >= 10 && digits.length <= 15 && /^[1-9]/.test(digits)) {
        return m; // international phone number
      }
      bump(counts, "ID_NUMBER");
      return "[ID_NUMBER]";
    }
    if (isPhoneLike(m)) return m;
    if (CURRENCY_CONTEXT.test(before)) return m;
    bump(counts, "ID_NUMBER");
    return "[ID_NUMBER]";
  });

  const redactions = REDACTION_TYPES.filter((t) => (counts[t] ?? 0) > 0).map((t) => ({
    type: t,
    count: counts[t]!,
  }));

  return { text, redactions, counts };
}
