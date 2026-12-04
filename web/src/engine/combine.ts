import {
  clamp01,
  type AppliedOverride,
  type Band,
} from "./types";

export function bandForScore(score: number): Band {
  if (score < 25) return "low";
  if (score < 60) return "moderate";
  return "high";
}

export interface CombineContext {
  asksForSecrets: boolean;
  remoteAccess: boolean;
  lookalikeLink: boolean;
}

export interface CombineResult {
  score: number;
  band: Band;
  appliedOverrides: AppliedOverride[];
}

/**
 * Noisy-OR combination: R = 1 − (1 − S)(1 − M) with S and M as fractions,
 * then band overrides that lift the band regardless of the arithmetic.
 */
export function combine(sourceScore: number, messageScore: number, ctx: CombineContext): CombineResult {
  const s = clamp01(sourceScore / 100);
  const m = clamp01(messageScore / 100);
  const score = Math.round((1 - (1 - s) * (1 - m)) * 100);
  let band = bandForScore(score);
  const appliedOverrides: AppliedOverride[] = [];

  const secretsOrRemote = ctx.asksForSecrets || ctx.remoteAccess;
  if (secretsOrRemote && ctx.lookalikeLink && band !== "high") {
    band = "high";
    appliedOverrides.push({ code: "secretsLookalikeFloorHigh" });
  } else if (secretsOrRemote && band === "low") {
    band = "moderate";
    appliedOverrides.push({ code: "secretsFloorModerate" });
  }

  return { score, band, appliedOverrides };
}
