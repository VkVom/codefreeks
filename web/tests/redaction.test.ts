import { describe, expect, it } from "vitest";
import { redactedMessageSchema } from "@/lib/contract";
import {
  buildRedactedMessageFromText,
  detectScript,
  extractEntities,
  redactText,
} from "@/lib/redaction";

describe("redactText — secret types", () => {
  it("redacts a labelled OTP (keyword before digits)", () => {
    const r = redactText("Your OTP is 482913");
    expect(r.text).toContain("[OTP]");
    expect(r.text).not.toContain("482913");
    expect(r.counts.OTP).toBe(1);
  });

  it("redacts OTP written as 'OTP: 123456'", () => {
    const r = redactText("OTP: 123456");
    expect(r.text).toBe("OTP: [OTP]");
    expect(r.counts.OTP).toBe(1);
  });

  it("redacts OTP when digits come first", () => {
    const r = redactText("123456 is your OTP");
    expect(r.text).toContain("[OTP]");
    expect(r.text).not.toContain("123456");
    expect(r.counts.OTP).toBe(1);
  });

  it("redacts Hindi OTP phrasing", () => {
    const r = redactText("कृपया अपना ओटीपी 918273 साझा करें");
    expect(r.text).toContain("[OTP]");
    expect(r.text).not.toContain("918273");
    expect(r.counts.OTP).toBe(1);
  });

  it("does not treat an [OTP] placeholder as new evidence to redact", () => {
    const body =
      "SBI: Your account will be blocked today. Share OTP [OTP] now or visit http://sbi-kyc.xyz/verify";
    const r = redactText(body);
    expect(r.text).toBe(body);
    expect(r.redactions).toEqual([]);
  });

  it("redacts PIN", () => {
    const r = redactText("Your ATM PIN is 1234");
    expect(r.text).toContain("[PIN]");
    expect(r.text).not.toContain("1234");
    expect(r.counts.PIN).toBe(1);
  });

  it("redacts CVV", () => {
    const r = redactText("Enter CVV 789");
    expect(r.text).toContain("[CVV]");
    expect(r.counts.CVV).toBe(1);
  });

  it("redacts passwords", () => {
    const r = redactText("Your password is hunter2!");
    expect(r.text).toContain("[PASSWORD]");
    expect(r.text).not.toContain("hunter2!");
    expect(r.counts.PASSWORD).toBe(1);
  });

  it("redacts bare Luhn-valid card numbers", () => {
    const r = redactText("Card used: 4111 1111 1111 1111 today");
    expect(r.text).toContain("[CARD_NO]");
    expect(r.text).not.toContain("4111");
    expect(r.counts.CARD_NO).toBe(1);
  });

  it("redacts card numbers with keyword even when Luhn fails", () => {
    const r = redactText("card number 1234567890123456");
    expect(r.text).toContain("[CARD_NO]");
    expect(r.text).not.toContain("1234567890123456");
    expect(r.counts.CARD_NO).toBe(1);
  });

  it("redacts grouped Aadhaar numbers", () => {
    const r = redactText("Aadhaar: 2345 6789 0123");
    expect(r.text).toContain("[AADHAAR]");
    expect(r.text).not.toContain("2345");
    expect(r.counts.AADHAAR).toBe(1);
  });

  it("redacts ungrouped Aadhaar with keyword context", () => {
    const r = redactText("my aadhar is 234567890123 ok");
    expect(r.text).toContain("[AADHAAR]");
    expect(r.text).not.toContain("234567890123");
    expect(r.counts.AADHAAR).toBe(1);
  });

  it("redacts PAN numbers", () => {
    const r = redactText("PAN: ABCDE1234F");
    expect(r.text).toContain("[PAN]");
    expect(r.text).not.toContain("ABCDE1234F");
    expect(r.counts.PAN).toBe(1);
  });

  it("redacts account numbers with keyword context", () => {
    const r = redactText("Account number 98765432109876 credited");
    expect(r.text).toContain("[ACCOUNT_NO]");
    expect(r.text).not.toContain("98765432109876");
    expect(r.counts.ACCOUNT_NO).toBe(1);
  });

  it("redacts reference numbers", () => {
    const r = redactText("reference number 5566778899");
    expect(r.text).toContain("[ID_NUMBER]");
    expect(r.text).not.toContain("5566778899");
    expect(r.counts.ID_NUMBER).toBe(1);
  });

  it("redacts long unlabelled digit runs (over-redact when unsure)", () => {
    const r = redactText("kindly check 4521667788 and confirm");
    expect(r.text).toContain("[ID_NUMBER]");
    expect(r.text).not.toContain("4521667788");
  });
});

describe("redactText — phone numbers preserved for source analysis", () => {
  it("keeps Indian mobile numbers", () => {
    const r = redactText("Call +91 98765 43210 or 9876543210");
    expect(r.text).toContain("9876543210");
    const { phones } = extractEntities(r.text);
    expect(phones.length).toBeGreaterThanOrEqual(2);
  });

  it("keeps toll-free numbers", () => {
    const r = redactText("Call the bank at 18602679999");
    expect(r.text).toContain("18602679999");
  });

  it("keeps currency amounts", () => {
    const r = redactText("Rs 500000 credited to your account");
    expect(r.text).toContain("500000");
  });
});

describe("redactText — URLs", () => {
  it("masks sensitive query values but preserves scheme, host and path", () => {
    const r = redactText(
      "visit https://sbi-kyc.xyz/verify?otp=123456&session=abc123secrettokenxyz for help",
    );
    expect(r.text).toContain("https://sbi-kyc.xyz/verify");
    expect(r.text).not.toContain("123456");
    expect(r.text).not.toContain("abc123secrettokenxyz");
    expect(r.text).toContain("otp=[OTP]");
    expect(r.text).toContain("session=[REDACTED]");
    expect(r.counts.OTP).toBe(1);
  });

  it("leaves query-less URLs untouched", () => {
    const body = "open http://sbi-kyc.xyz/verify immediately";
    const r = redactText(body);
    expect(r.text).toContain("http://sbi-kyc.xyz/verify");
  });

  it("masks basic-auth credentials in URLs", () => {
    const r = redactText("see https://user:secret123@files.example.com/a");
    expect(r.text).not.toContain("secret123");
    expect(r.text).toContain("files.example.com");
  });
});

describe("extraction", () => {
  it("extracts URLs, phones, emails and UPI ids", () => {
    const entities = extractEntities(
      "Pay to fraud@okaxis or mail support@sbi.co, visit https://pay-secure.xyz/a?x=b, call 9876543210",
    );
    expect(entities.urls.some((u) => u.includes("pay-secure.xyz"))).toBe(true);
    expect(entities.emails).toContain("support@sbi.co");
    expect(entities.upiIds).toContain("fraud@okaxis");
    expect(entities.phones.some((p) => p.includes("9876543210"))).toBe(true);
  });

  it("does not mistake an email for a UPI id", () => {
    const entities = extractEntities("write to sbi.support@sbi.co today");
    expect(entities.upiIds).toEqual([]);
    expect(entities.emails).toContain("sbi.support@sbi.co");
  });

  it("extracts mentioned time phrases", () => {
    const entities = extractEntities("Reply within 2 hours, today only");
    expect(entities.mentionedTimes.some((t) => /2 hours/i.test(t))).toBe(true);
    expect(entities.mentionedTimes.some((t) => /today/i.test(t))).toBe(true);
  });
});

describe("detectScript", () => {
  it("detects English", () => {
    expect(detectScript("Your account has been credited")).toBe("en");
  });
  it("detects Hindi", () => {
    expect(detectScript("आपका खाता अवरुद्ध है")).toBe("hi");
  });
  it("detects mixed scripts", () => {
    expect(detectScript("आपका OTP 123456 है")).toBe("mixed");
  });
  it("returns unknown for Kannada-only text", () => {
    expect(detectScript("ಇದು ಒಂದು ಸಂದೇಶ").trim()).toMatch(/unknown|mixed/);
  });
});

describe("buildRedactedMessageFromText", () => {
  it("produces a message that validates against the contract schema", () => {
    const msg = buildRedactedMessageFromText(
      "SBI: Your OTP is 482913. Share it and visit http://sbi-kyc.xyz/verify?otp=482913",
      "VM-SBIINB",
    );
    const parsed = redactedMessageSchema.safeParse(msg);
    expect(
      parsed.success,
      parsed.success ? "" : JSON.stringify((parsed as { error?: { issues: unknown } }).error?.issues),
    ).toBe(true);
    expect(msg.schemaVersion).toBe(1);
    expect(msg.bodyText).not.toContain("482913");
    expect(msg.redactions.some((r) => r.type === "OTP")).toBe(true);
    expect(msg.extracted.urls.length).toBeGreaterThan(0);
  });

  it("handles empty sender hints as null", () => {
    const msg = buildRedactedMessageFromText("hello", "   ");
    expect(msg.senderHint).toBeNull();
    expect(redactedMessageSchema.safeParse(msg).success).toBe(true);
  });
});
