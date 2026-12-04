import type { RedactedMessage } from "@/lib/contract";
import { buildRedactedMessageFromText } from "@/lib/redaction";
import { analyzeMessage } from "./message";
import { analyzeSource } from "./source";
import { combine } from "./combine";
import { buildConfidence } from "./confidence";
import { buildExplanation } from "./explanation";
import { FORMULA, type AnalysisResult } from "./types";

const PLACEHOLDER_RE = /\[[A-Z_]{2,}\]/g;

function countPlaceholders(text: string): number {
  return text.match(PLACEHOLDER_RE)?.length ?? 0;
}

/**
 * Analyses an already-redacted contract message. Pure function: no I/O,
 * no network, no link fetching — URLs are parsed only.
 */
export function analyzeRedactedMessage(msg: RedactedMessage): AnalysisResult {
  const bodyText = msg.bodyText;
  const extracted = msg.extracted;

  const source = analyzeSource({
    senderHint: msg.senderHint,
    bodyText,
    urls: extracted.urls,
    phones: extracted.phones,
    upiIds: extracted.upiIds,
  });

  const message = analyzeMessage({
    bodyText,
    mentionedTimes: extracted.mentionedTimes,
  });

  const lookalikeLink = source.urls.some(
    (u) =>
      u.features.includes("lookalikeSpelling") ||
      u.features.includes("brandOnUnrelatedDomain"),
  );
  const asksForSecrets = message.triggers.some((t) => t.family === "asksForSecrets");
  const remoteAccess = message.triggers.some((t) => t.family === "remoteAccess");

  const { score, band, appliedOverrides } = combine(source.score, message.score, {
    asksForSecrets,
    remoteAccess,
    lookalikeLink,
  });

  const { confidence, reasons } = buildConfidence({
    ocrConfidence: msg.ocrConfidence,
    ocrLanguage: msg.ocrLanguage,
    bodyText,
    senderPresent: msg.senderHint !== null,
    senderType: source.senderType,
    placeholderCount: countPlaceholders(bodyText),
  });

  return {
    analysisVersion: 1,
    band,
    score,
    sourceScore: source.score,
    messageScore: message.score,
    appliedOverrides,
    confidence,
    confidenceReasons: reasons,
    rules: message.triggers,
    source: {
      senderType: source.senderType,
      clues: source.clues,
      urls: source.urls,
      claimedBrands: source.claimedBrands,
      brandMismatch: source.brandMismatch,
    },
    explanation: buildExplanation({
      band,
      confidence,
      confidenceReasons: reasons,
      message,
      source,
    }),
    formula: FORMULA,
  };
}

/** Convenience path used by paste flow and tests: redact, then analyse. */
export function analyzeText(rawText: string, senderHint: string | null = null): AnalysisResult {
  return analyzeRedactedMessage(buildRedactedMessageFromText(rawText, senderHint));
}
