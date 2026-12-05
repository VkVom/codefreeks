import { redactText } from "./redact";
import { extractEntities } from "./extract";
import type { RedactedMessage } from "@/lib/contract";

/**
 * Re-runs redaction and extraction server-side so the stored record never
 * contains anything the client forgot to hide (paste builds the message in
 * the browser; OCR clients send their own). OCR metadata is preserved.
 */
export function canonicalizeRedactedMessage(msg: RedactedMessage): RedactedMessage {
  const { text, redactions } = redactText(msg.bodyText);
  const extracted = extractEntities(text);
  return { ...msg, bodyText: text, redactions, extracted };
}
