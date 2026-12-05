import type { Confidence } from "./types";

export interface ConfidenceInput {
  ocrConfidence: number | null;
  ocrLanguage: "en" | "hi" | "mixed" | "unknown";
  bodyText: string;
  senderPresent: boolean;
  senderType: string;
  placeholderCount: number;
}

export interface ConfidenceResult {
  confidence: Confidence;
  reasons: string[];
}

/**
 * Confidence is deliberately separate from risk. It answers "how much can
 * this result be trusted?", not "how scammy is it?".
 *
 * Reasons are language-neutral codes rendered by the UI.
 */
export function buildConfidence(input: ConfidenceInput): ConfidenceResult {
  // 3 = High, 2 = Medium, <=1 = Low
  let level = 3;
  const reasons: string[] = [];

  if (input.ocrConfidence !== null && input.ocrConfidence < 0.7) {
    level -= 1;
    reasons.push("lowOcrConfidence");
  }
  if (input.bodyText.trim().length < 60) {
    level -= 1;
    reasons.push("veryShortMessage");
  }
  if (input.ocrLanguage === "mixed" || input.ocrLanguage === "unknown") {
    level -= 1;
    reasons.push("mixedOrUnknownScript");
  }
  if (!input.senderPresent) {
    level -= 1;
    reasons.push("missingSender");
  } else if (input.senderType === "mobile" || input.senderType === "international") {
    level -= 1;
    reasons.push("unidentifiableSource");
  }
  if (input.placeholderCount >= 4) {
    level -= 1;
    reasons.push("manyPlaceholders");
  }

  const clamped = Math.min(3, Math.max(0, level));
  const confidence: Confidence = clamped >= 3 ? "high" : clamped === 2 ? "medium" : "low";
  return { confidence, reasons };
}
