import { describe, expect, it } from "vitest";
import { analyzeRedactedMessage, analyzeText } from "@/engine/analyze";
import { analyzeMessage, FAMILY_WEIGHTS } from "@/engine/message";
import { bandForScore, combine } from "@/engine/combine";
import { buildConfidence } from "@/engine/confidence";
import { classifySender } from "@/engine/source";
import { buildRedactedMessageFromText } from "@/lib/redaction";
import { redactedMessageSchema } from "@/lib/contract";

describe("bandForScore", () => {
  it("uses 25/60 thresholds", () => {
    expect(bandForScore(0)).toBe("low");
    expect(bandForScore(24)).toBe("low");
    expect(bandForScore(25)).toBe("moderate");
    expect(bandForScore(59)).toBe("moderate");
    expect(bandForScore(60)).toBe("high");
    expect(bandForScore(100)).toBe("high");
  });
});

describe("combine", () => {
  it("applies noisy-OR combination", () => {
    expect(combine(0, 0, { asksForSecrets: false, remoteAccess: false, lookalikeLink: false })).toMatchObject({ score: 0, band: "low" });
    expect(combine(100, 100, { asksForSecrets: false, remoteAccess: false, lookalikeLink: false })).toMatchObject({ score: 100, band: "high" });
    // 1 − (1−0.5)(1−0.5) = 0.75
    expect(combine(50, 50, { asksForSecrets: false, remoteAccess: false, lookalikeLink: false }).score).toBe(75);
    expect(combine(0, 30, { asksForSecrets: false, remoteAccess: false, lookalikeLink: false }).band).toBe("moderate");
  });

  it("floors to moderate when secrets/remote access are present", () => {
    const r = combine(5, 10, { asksForSecrets: true, remoteAccess: false, lookalikeLink: false });
    expect(r.band).toBe("moderate");
    expect(r.appliedOverrides).toEqual([{ code: "secretsFloorModerate" }]);
  });

  it("floors to high with secrets + lookalike link", () => {
    const r = combine(15, 20, { asksForSecrets: true, remoteAccess: false, lookalikeLink: true });
    expect(r.band).toBe("high");
    expect(r.appliedOverrides).toEqual([{ code: "secretsLookalikeFloorHigh" }]);
  });

  it("does not apply a floor when no strong signal fires", () => {
    const r = combine(5, 10, { asksForSecrets: false, remoteAccess: false, lookalikeLink: true });
    expect(r.band).toBe("low");
    expect(r.appliedOverrides).toEqual([]);
  });

  it("records no override when the score is already high", () => {
    const r = combine(95, 50, { asksForSecrets: true, remoteAccess: false, lookalikeLink: true });
    expect(r.band).toBe("high");
    expect(r.appliedOverrides).toEqual([]);
  });
});

describe("message families", () => {
  const families: [string, Parameters<typeof analyzeMessage>[0]["bodyText"]][] = [
    ["asksForSecrets", "Share your OTP immediately with our executive"],
    ["remoteAccess", "Install the AnyDesk app so we can screen share"],
    ["threat", "Your account will be blocked within 1 hour"],
    ["urgency", "Verify within 2 hours or it expires"],
    ["prize", "Congratulations! You have won 25000 in the lucky draw"],
    ["kyc", "Update your KYC now to keep your account active"],
    ["paymentPressure", "Pay the nominal fee to release your refund"],
    ["authority", "RBI has directed all accounts to be verified"],
    ["secrecy", "Do not tell the bank about this conversation"],
    ["jobScam", "Work from home job, earn 500 daily, join our telegram group"],
    ["unknownCta", "WhatsApp on this number for details"],
  ];

  for (const [family, text] of families) {
    it(`fires ${family}`, () => {
      const r = analyzeMessage({ bodyText: text, mentionedTimes: [] });
      expect(r.triggers.map((t) => t.family)).toContain(family);
      expect(r.score).toBeGreaterThan(0);
      expect(r.triggers[0]?.quote.length).toBeGreaterThan(0);
    });
  }

  it("uses declared family weights only once each", () => {
    const r = analyzeMessage({
      bodyText: "Share your OTP now and share it with our team too",
      mentionedTimes: [],
    });
    const secret = r.triggers.filter((t) => t.family === "asksForSecrets");
    expect(secret).toHaveLength(1);
    expect(secret[0]?.weight).toBe(FAMILY_WEIGHTS.asksForSecrets);
  });

  it.each([
    ["asksForSecrets", "Send your verification code to our support agent"],
    ["remoteAccess", "Download the APK from this WhatsApp link and install it"],
    ["paymentPressure", "Scan this QR code to receive your refund"],
    ["paymentPressure", "Your parcel is held in customs pay a release fee"],
    ["threat", "Your electricity will be disconnected today"],
    ["jobScam", "Recharge your wallet to unlock task earnings"],
  ] as const)("detects additional %s signals", (family, text) => {
    const result = analyzeMessage({ bodyText: text, mentionedTimes: [] });
    expect(result.triggers.map((trigger) => trigger.family)).toContain(family);
  });

  it.each([
    ["remoteAccess", "Do not install APKs from WhatsApp links"],
    ["paymentPressure", "Never scan a QR code to receive money"],
  ] as const)("does not flag safety wording for %s", (family, text) => {
    const result = analyzeMessage({ bodyText: text, mentionedTimes: [] });
    expect(result.triggers.map((trigger) => trigger.family)).not.toContain(family);
  });
});

describe("genuine safety wording is not flagged", () => {
  it("does not flag English do-not-share warnings", () => {
    const r = analyzeMessage({
      bodyText: "HDFC Bank: Do not share this OTP with anyone. We will never ask for it.",
      mentionedTimes: [],
    });
    expect(r.triggers.map((t) => t.family)).not.toContain("asksForSecrets");
  });

  it("does not flag Hindi do-not-share warnings", () => {
    const r = analyzeMessage({
      bodyText: "SBI: कृपया अपना ओटीपी साझा नहीं करें। ओटीपी न बताएं किसी को।",
      mentionedTimes: [],
    });
    expect(r.triggers.map((t) => t.family)).not.toContain("asksForSecrets");
  });

  it("does not flag a bare OTP placeholder as evidence", () => {
    const r = analyzeMessage({ bodyText: "Your OTP is [OTP].", mentionedTimes: [] });
    expect(r.triggers.map((t) => t.family)).not.toContain("asksForSecrets");
    expect(r.score).toBe(0);
  });
});

describe("confidence", () => {
  it("starts high with clean inputs", () => {
    const r = buildConfidence({
      ocrConfidence: 0.95,
      ocrLanguage: "en",
      bodyText: "A".repeat(120),
      senderPresent: true,
      senderType: "header",
      placeholderCount: 0,
    });
    expect(r.confidence).toBe("high");
    expect(r.reasons).toEqual([]);
  });

  it("drops for short, senderless, low-OCR messages", () => {
    const r = buildConfidence({
      ocrConfidence: 0.4,
      ocrLanguage: "mixed",
      bodyText: "short",
      senderPresent: false,
      senderType: "unknown",
      placeholderCount: 5,
    });
    expect(r.confidence).toBe("low");
    expect(r.reasons).toContain("lowOcrConfidence");
    expect(r.reasons).toContain("veryShortMessage");
    expect(r.reasons).toContain("mixedOrUnknownScript");
    expect(r.reasons).toContain("missingSender");
    expect(r.reasons).toContain("manyPlaceholders");
  });

  it("treats mobile senders as unidentifiable", () => {
    const r = buildConfidence({
      ocrConfidence: 0.9,
      ocrLanguage: "en",
      bodyText: "B".repeat(200),
      senderPresent: true,
      senderType: "mobile",
      placeholderCount: 0,
    });
    expect(r.reasons).toContain("unidentifiableSource");
    expect(r.confidence).toBe("medium");
  });
});

describe("classifySender", () => {
  it("classifies Indian sender shapes", () => {
    expect(classifySender(null)).toBe("unknown");
    expect(classifySender("VM-SBIINB")).toBe("header");
    expect(classifySender("9876543210")).toBe("mobile");
    expect(classifySender("+91 98765 43210")).toBe("mobile");
    expect(classifySender("+44 7911 123456")).toBe("international");
    expect(classifySender("alerts@sbi.co.in")).toBe("email");
  });
});

describe("end-to-end analysis", () => {
  it("rates the SBI contract example as high risk", () => {
    const msg = buildRedactedMessageFromText(
      "SBI: Your account will be blocked today. Share OTP now or visit http://sbi-kyc.xyz/verify",
      "VM-SBIINB",
    );
    expect(redactedMessageSchema.safeParse(msg).success).toBe(true);
    const r = analyzeRedactedMessage(msg);

    expect(r.band).toBe("high");
    expect(r.score).toBeGreaterThanOrEqual(60);
    expect(r.rules.map((t) => t.family)).toContain("asksForSecrets");
    expect(r.rules.map((t) => t.family)).toContain("threat");
    expect(r.source.clues).toContain("brandOnUnrelatedDomain");
    expect(r.source.clues).toContain("suspiciousTld");
    expect(r.source.claimedBrands.length).toBeGreaterThan(0);
    expect(r.confidence).toBe("high");
    expect(r.explanation.summaryKey).toBe("result.summary.high");
    expect(r.formula).toContain("1 − (1 − S)");
  });

  it("rates a genuine bank warning as low risk", () => {
    const r = analyzeText(
      "HDFC Bank: Do not share this OTP with anyone. We will never ask for it. For help call 18602679999.",
      "AD-HDFCBK",
    );
    expect(r.band).toBe("low");
    expect(r.score).toBeLessThan(25);
    expect(r.rules.map((t) => t.family)).not.toContain("asksForSecrets");
    expect(r.appliedOverrides).toEqual([]);
  });

  it("keeps an unrelated ordinary message at low risk", () => {
    const r = analyzeText("Your parcel will be delivered tomorrow by our courier partner.");
    expect(r.band).toBe("low");
    expect(r.score).toBeLessThan(25);
    expect(r.rules).toEqual([]);
  });

  it("produces quoted evidence from redacted text only", () => {
    const r = analyzeText(
      "SBI: Share OTP 123456 within 1 hour or your account will be blocked. Visit http://sbi-kyc.xyz/a",
      "VM-SBIINB",
    );
    expect(r.rules.length).toBeGreaterThan(0);
    for (const rule of r.rules) {
      expect(rule.quote).not.toMatch(/\b123456\b/);
      expect(rule.quote.length).toBeLessThanOrEqual(140);
    }
  });

  it("lifts a lookalike-link OTP message to high", () => {
    const r = analyzeText(
      "Verify your account: enter OTP on the link http://hdfc-kyc.xyz/login",
      "VM-XYZPAY",
    );
    expect(r.rules.map((t) => t.family)).toContain("asksForSecrets");
    expect(r.source.clues).toContain("brandOnUnrelatedDomain");
    expect(r.band).toBe("high");
    expect(r.score).toBeGreaterThanOrEqual(60);
  });
});
