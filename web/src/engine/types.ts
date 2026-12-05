export type Band = "low" | "moderate" | "high";
export type Confidence = "low" | "medium" | "high";

export type SenderType = "header" | "mobile" | "international" | "email" | "unknown";

export type RuleFamilyId =
  | "asksForSecrets"
  | "remoteAccess"
  | "threat"
  | "urgency"
  | "prize"
  | "kyc"
  | "paymentPressure"
  | "authority"
  | "secrecy"
  | "jobScam"
  | "unknownCta";

export interface RuleTrigger {
  family: RuleFamilyId;
  weight: number;
  quote: string;
}

export interface MessageAnalysis {
  score: number;
  triggers: RuleTrigger[];
}

export type SourceClueCode =
  | "brandClaimOnPlainSender"
  | "senderBrandMismatch"
  | "shortener"
  | "ipHost"
  | "deepSubdomains"
  | "suspiciousTld"
  | "punycode"
  | "mixedScript"
  | "brandOnUnrelatedDomain"
  | "lookalikeSpelling"
  | "internationalSender"
  | "emailSender"
  | "bankContactNumber"
  | "upiBrandMismatch"
  | "upiUnknownHandle";

export interface UrlInfo {
  raw: string;
  host: string;
  registrableDomain: string;
  features: SourceClueCode[];
  lookalikeBrand: string | null;
}

export interface SourceAnalysis {
  score: number;
  senderType: SenderType;
  clues: SourceClueCode[];
  urls: UrlInfo[];
  claimedBrands: string[];
  brandMismatch: boolean;
}

export interface AppliedOverride {
  code: "secretsFloorModerate" | "secretsLookalikeFloorHigh";
}

export interface Explanation {
  summaryKey: string;
  verifyKey: string;
  confidenceNoteKey: string | null;
  rules: { family: RuleFamilyId; quote: string; weight: number }[];
  sourceClues: SourceClueCode[];
}

export interface AnalysisResult {
  analysisVersion: 1;
  band: Band;
  score: number;
  sourceScore: number;
  messageScore: number;
  appliedOverrides: AppliedOverride[];
  confidence: Confidence;
  confidenceReasons: string[];
  rules: RuleTrigger[];
  source: {
    senderType: SenderType;
    clues: SourceClueCode[];
    urls: UrlInfo[];
    claimedBrands: string[];
    brandMismatch: boolean;
  };
  explanation: Explanation;
  formula: string;
}

/** Noisy-OR combination: R = 1 − (1 − S)(1 − M), scores as 0–100. */
export const FORMULA = "R = 1 − (1 − S) × (1 − M)";

export function clamp01(n: number): number {
  return Math.min(1, Math.max(0, n));
}

/**
 * Diminishing-returns accumulation of rule weights: many weak signals add
 * up more slowly than strong ones. Returns a 0–100 score.
 */
export function diminishingSum(weights: number[]): number {
  let complement = 1;
  for (const w of weights) {
    complement *= 1 - clamp01(w / 100);
  }
  return Math.round((1 - complement) * 100);
}
