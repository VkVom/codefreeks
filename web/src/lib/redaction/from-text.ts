import type { RedactedMessage } from "@/lib/contract";
import { redactText } from "./redact";
import { extractEntities } from "./extract";

const DEVANAGARI_RE = /[\u0900-\u097F]/;
const KANNADA_RE = /[\u0C80-\u0CFF]/;
const LATIN_RE = /[a-zA-Z]/;

/**
 * Best-effort script detection for pasted text. The contract only allows
 * en / hi / mixed / unknown, so Kannada-only text maps to `unknown`.
 */
export function detectScript(text: string): "en" | "hi" | "mixed" | "unknown" {
  const deva = DEVANAGARI_RE.test(text);
  const kn = KANNADA_RE.test(text);
  const latin = LATIN_RE.test(text);

  const scripts = [deva, kn, latin].filter(Boolean).length;
  if (scripts === 0) return "unknown";
  if (scripts > 1) return "mixed";
  if (deva) return "hi";
  if (latin) return "en";
  return "unknown";
}

/**
 * Runs the redaction port over pasted text and builds a contract-shaped
 * RedactedMessage (schemaVersion 1) without any OCR metadata.
 */
export function buildRedactedMessageFromText(
  rawText: string,
  senderHint: string | null = null,
): RedactedMessage {
  const input = rawText.replace(/\u0000/g, "").trim();
  const { text, redactions } = redactText(input);
  const extracted = extractEntities(text);

  return {
    schemaVersion: 1,
    bodyText: text,
    senderHint: senderHint !== null && senderHint.trim() !== "" ? senderHint.trim() : null,
    receivedAtHint: null,
    redactions,
    extracted,
    ocrLanguage: detectScript(text),
    ocrConfidence: null,
    timestamp: new Date().toISOString(),
  };
}
