import type {
  Band,
  Confidence,
  Explanation,
  MessageAnalysis,
  SourceAnalysis,
} from "./types";

export interface ExplanationInput {
  band: Band;
  confidence: Confidence;
  confidenceReasons: string[];
  message: MessageAnalysis;
  source: SourceAnalysis;
}

/**
 * Builds a language-neutral explanation: keys and codes only, no prose.
 * The dashboard renders them through `messages/{en,hi,kn}.json`, so the
 * language can switch without re-running analysis.
 */
export function buildExplanation(input: ExplanationInput): Explanation {
  return {
    summaryKey: `result.summary.${input.band}`,
    verifyKey: `result.verify.${input.band}`,
    confidenceNoteKey: input.confidenceReasons.length > 0 ? "result.confidenceNote" : null,
    rules: input.message.triggers.map((t) => ({
      family: t.family,
      quote: t.quote,
      weight: t.weight,
    })),
    sourceClues: input.source.clues,
  };
}
