import { describe, expect, it } from "vitest";
import { redactText } from "@/lib/redaction";

/**
 * Zero-leak leak test: generated sentences with random secrets in many
 * positions. Synthetic data only.
 */

// Deterministic PRNG so failures are reproducible
function makeRng(seed: number) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 0x100000000;
  };
}

function digits(rng: () => number, n: number): string {
  let out = "";
  for (let i = 0; i < n; i++) out += Math.floor(rng() * 10);
  return out;
}

function luhnCard(rng: () => number): string {
  const body = digits(rng, 15);
  let sum = 0;
  let alt = true;
  for (let i = body.length - 1; i >= 0; i--) {
    let d = body.charCodeAt(i) - 48;
    if (alt) {
      d *= 2;
      if (d > 9) d -= 9;
    }
    sum += d;
    alt = !alt;
  }
  const check = (10 - (sum % 10)) % 10;
  return body + String(check);
}

function pan(rng: () => number): string {
  const letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
  let out = "";
  for (let i = 0; i < 5; i++) out += letters[Math.floor(rng() * 26)];
  out += digits(rng, 4);
  out += letters[Math.floor(rng() * 26)];
  return out;
}

function password(rng: () => number): string {
  const chars = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#$";
  let out = "";
  for (let i = 0; i < 12; i++) out += chars[Math.floor(rng() * chars.length)];
  return out;
}

interface Case {
  secret: string;
  template: (secret: string) => string;
}

function buildCases(rng: () => number): Case[] {
  const cases: Case[] = [];

  // OTP (6 digits) — keyword context required
  for (let i = 0; i < 30; i++) {
    const s = digits(rng, 6);
    const pick = i % 5;
    if (pick === 0) cases.push({ secret: s, template: (x) => `Your OTP is ${x}. Do not share.` });
    if (pick === 1) cases.push({ secret: s, template: (x) => `otp: ${x}` });
    if (pick === 2) cases.push({ secret: s, template: (x) => `${x} is your verification code` });
    if (pick === 3) cases.push({ secret: s, template: (x) => `आपका ओटीपी ${x} है` });
    if (pick === 4) cases.push({ secret: s, template: (x) => `Login code ${x} valid 10 minutes` });
  }

  // PIN (4 digits)
  for (let i = 0; i < 15; i++) {
    const s = digits(rng, 4);
    cases.push({ secret: s, template: (x) => `Your ATM PIN is ${x}` });
  }

  // Password
  for (let i = 0; i < 15; i++) {
    const s = password(rng);
    cases.push({ secret: s, template: (x) => `your password is ${x} for net banking` });
  }

  // Card numbers
  for (let i = 0; i < 30; i++) {
    const s = luhnCard(rng);
    const spaced = s.replace(/(.{4})/g, "$1 ").trim();
    const pick = i % 3;
    if (pick === 0) cases.push({ secret: s, template: (x) => `card no. ${x}` });
    if (pick === 1) cases.push({ secret: spaced, template: (x) => `use card ${x} for payment` });
    if (pick === 2) cases.push({ secret: s, template: (x) => `payment with ${x} declined` });
  }

  // Aadhaar (12 digits)
  for (let i = 0; i < 20; i++) {
    const s = digits(rng, 12);
    const pick = i % 3;
    if (pick === 0) cases.push({ secret: s, template: (x) => `Aadhaar ${x} updated` });
    if (pick === 1) {
      const grouped = s.replace(/(\d{4})(\d{4})(\d{4})/, "$1 $2 $3");
      cases.push({ secret: s, template: () => `aadhaar: ${grouped}` });
    }
    if (pick === 2) cases.push({ secret: s, template: (x) => `verify ${x} immediately` });
  }

  // PAN
  for (let i = 0; i < 15; i++) {
    const s = pan(rng);
    cases.push({ secret: s, template: (x) => `PAN ${x} on record` });
  }

  // Account numbers (14 digits — not phone shaped)
  for (let i = 0; i < 20; i++) {
    const s = digits(rng, 14);
    const pick = i % 2;
    if (pick === 0) cases.push({ secret: s, template: (x) => `account number ${x}` });
    if (pick === 1) cases.push({ secret: s, template: (x) => `a/c ${x} is active` });
  }

  // Generic long digit runs (7–12 digits, not phone shaped)
  for (let i = 0; i < 30; i++) {
    const len = 7 + (i % 6);
    let s = digits(rng, len);
    if (/^[6-9]\d{9}$/.test(s)) s = "4" + s.slice(1);
    const pick = i % 3;
    if (pick === 0) cases.push({ secret: s, template: (x) => `reference ${x} for order` });
    if (pick === 1) cases.push({ secret: s, template: (x) => `kindly confirm ${x} today` });
    if (pick === 2) cases.push({ secret: s, template: (x) => `details ${x} are wrong` });
  }

  // Secrets inside URLs
  for (let i = 0; i < 20; i++) {
    const s = digits(rng, 8);
    cases.push({
      secret: s,
      template: (x) => `verify at https://login-secure.xyz/v?otp=${x}&session=abc123xyz token`,
    });
  }

  return cases;
}

describe("redaction leak tests", () => {
  it("never leaks generated secrets (zero leaks across generated cases)", () => {
    const rng = makeRng(20261204);
    const cases = buildCases(rng);
    const leaks: { secret: string; template: string; output: string }[] = [];

    for (const c of cases) {
      const input = c.template(c.secret);
      const out = redactText(input);
      if (out.text.includes(c.secret)) {
        leaks.push({ secret: c.secret, template: input, output: out.text });
      }
    }

    expect(leaks, JSON.stringify(leaks, null, 2)).toHaveLength(0);
    expect(cases.length).toBeGreaterThanOrEqual(190);
  });

  it("never leaks secrets placed at random positions in paragraphs", () => {
    const rng = makeRng(987654321);
    const leaks: string[] = [];

    for (let i = 0; i < 100; i++) {
      const otp = digits(rng, 6);
      const card = luhnCard(rng);
      const acct = digits(rng, 14);
      const panNo = pan(rng);

      const fragments = [
        `Dear customer,`,
        `your otp is ${otp}`,
        `for card ${card}`,
        `account number ${acct}`,
        `pan ${panNo}`,
        `visit https://offers.example.com/deal?token=abc123secret99`,
        `call 9876543210 if required`,
        `Regards, Support`,
      ];
      // shuffle fragment order deterministically
      for (let j = fragments.length - 1; j > 0; j--) {
        const k = Math.floor(rng() * (j + 1));
        [fragments[j], fragments[k]] = [fragments[k], fragments[j]];
      }
      const paragraph = fragments.join(" ");
      const out = redactText(paragraph);
      for (const secret of [otp, card, acct, panNo]) {
        if (out.text.includes(secret)) leaks.push(paragraph + " -> " + out.text);
      }
      if (out.text.includes("abc123secret99")) leaks.push(paragraph + " -> " + out.text);
    }

    expect(leaks, JSON.stringify(leaks, null, 2)).toHaveLength(0);
  });
});
