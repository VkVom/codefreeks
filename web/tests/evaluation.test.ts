import { describe, expect, it } from "vitest";
import { analyzeText } from "@/engine/analyze";
import { bandForScore } from "@/engine/combine";
import { CORPUS, bandRank } from "./evaluation/corpus";

describe("evaluation corpus", () => {
  const scams = CORPUS.filter((e) => e.kind === "scam");
  const genuine = CORPUS.filter((e) => e.kind === "genuine");

  it("covers both classes", () => {
    expect(CORPUS.length).toBeGreaterThanOrEqual(50);
    expect(scams.length).toBeGreaterThanOrEqual(20);
    expect(genuine.length).toBeGreaterThanOrEqual(20);
  });

  for (const entry of scams) {
    it(`${entry.id}: reaches at least ${entry.minBand}`, () => {
      const r = analyzeText(entry.text, entry.senderHint ?? null);
      expect(bandRank(r.band), `score=${r.score} rules=${r.rules.map((t) => `${t.family}:${t.weight}`).join(",")} clues=${r.source.clues.join(",")}`).toBeGreaterThanOrEqual(
        bandRank(entry.minBand ?? "moderate"),
      );
    });
  }

  for (const entry of genuine) {
    it(`${entry.id}: stays low risk`, () => {
      const r = analyzeText(entry.text, entry.senderHint ?? null);
      expect(
        bandRank(r.band),
        `score=${r.score} rules=${r.rules.map((t) => `${t.family}:${t.weight}`).join(",")} clues=${r.source.clues.join(",")}`,
      ).toBe(bandRank("low"));
      expect(bandForScore(r.score)).toBe("low");
      expect(r.appliedOverrides).toEqual([]);
    });
  }

  it("keeps rules tied to quoted evidence", () => {
    for (const entry of CORPUS) {
      const r = analyzeText(entry.text, entry.senderHint ?? null);
      for (const rule of r.rules) {
        expect(rule.quote.trim().length).toBeGreaterThan(0);
        expect(rule.weight).toBeGreaterThan(0);
      }
    }
  });
});
