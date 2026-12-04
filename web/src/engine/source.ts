import {
  BRANDS,
  brandsForUpiHandle,
  findClaimedBrands,
  hostTokens,
  isLegitDomain,
  matchBrandToken,
  normalizeHost,
  registrableDomain,
} from "./brands";
import { extractHost } from "@/lib/redaction/url";
import {
  diminishingSum,
  type SenderType,
  type SourceAnalysis,
  type SourceClueCode,
  type UrlInfo,
} from "./types";

const SHORTENERS = new Set([
  "bit.ly",
  "tinyurl.com",
  "t.co",
  "goo.gl",
  "is.gd",
  "ow.ly",
  "cutt.ly",
  "cutt.us",
  "shorturl.at",
  "rb.gy",
  "rebrand.ly",
  "s.id",
  "tiny.cc",
  "v.gd",
  "lnkd.in",
  "bl.ink",
  "soo.gd",
  "trib.al",
  "href.li",
]);

const SUSPICIOUS_TLDS = new Set([
  "xyz",
  "top",
  "click",
  "zip",
  "mov",
  "club",
  "online",
  "site",
  "shop",
  "live",
  "fun",
  "icu",
  "cfd",
  "rest",
  "bond",
  "quest",
  "surf",
  "monster",
  "cyou",
  "buzz",
  "fit",
  "loan",
  "racing",
  "win",
  "gdn",
  "rest",
  "accountant",
  "science",
  "stream",
  "download",
  "party",
  "trade",
]);

export const CLUE_WEIGHTS: Record<SourceClueCode, number> = {
  brandClaimOnPlainSender: 25,
  senderBrandMismatch: 25,
  shortener: 30,
  ipHost: 40,
  deepSubdomains: 20,
  suspiciousTld: 25,
  punycode: 45,
  mixedScript: 40,
  brandOnUnrelatedDomain: 35,
  lookalikeSpelling: 40,
  internationalSender: 15,
  emailSender: 20,
  bankContactNumber: 20,
  upiBrandMismatch: 30,
  upiUnknownHandle: 15,
};

const IP_HOST_RE = /^\d{1,3}(?:\.\d{1,3}){3}$/;
const HEADER_RE = /^[A-Za-z]{1,6}-[A-Za-z0-9&]{3,12}$/;
const IN_MOBILE_RE = /^(?:\+91[\s-]?)?[6-9]\d{9}$/;
const INTERNATIONAL_RE = /^(?:\+|00)\d{10,15}$/;

export function classifySender(senderHint: string | null): SenderType {
  if (!senderHint) return "unknown";
  const s = senderHint.trim();
  if (s === "") return "unknown";
  if (s.includes("@")) return "email";
  if (HEADER_RE.test(s)) return "header";
  if (IN_MOBILE_RE.test(s.replace(/[\s-]/g, "")) || IN_MOBILE_RE.test(s)) return "mobile";
  if (INTERNATIONAL_RE.test(s.replace(/[\s-]/g, ""))) return "international";
  // Digits that don't fit the Indian mobile shape still count as numbers
  if (/^\+?\d[\d\s-]{6,}$/.test(s)) {
    return s.replace(/[\s-]/g, "").startsWith("91") &&
      IN_MOBILE_RE.test(s.replace(/[\s-]/g, "").slice(2))
      ? "mobile"
      : "international";
  }
  // Alphanumeric sender ids that don't match the header style
  return "unknown";
}

function urlFeatures(rawUrl: string): UrlInfo {
  const rawHost = extractHost(rawUrl);
  let host = "";
  let parsed: URL | null = null;
  try {
    parsed = new URL(/^[a-z]+:\/\//i.test(rawUrl) ? rawUrl : `http://${rawUrl}`);
    host = normalizeHost(parsed.hostname);
  } catch {
    // IDNA-invalid (punycode) hosts: use the raw host so they are still judged
    host = normalizeHost(rawHost ?? "");
  }
  if (!host) host = normalizeHost(rawHost ?? "");

  const features: SourceClueCode[] = [];
  let lookalikeBrand: string | null = null;

  const labels = host.split(".").filter(Boolean);
  const sld = registrableDomain(host);

  if (SHORTENERS.has(host)) features.push("shortener");
  if (IP_HOST_RE.test(host)) features.push("ipHost");
  if (labels.length >= 4 && !IP_HOST_RE.test(host)) features.push("deepSubdomains");
  const tld = labels[labels.length - 1] ?? "";
  if (SUSPICIOUS_TLDS.has(tld)) features.push("suspiciousTld");
  if (host.includes("xn--")) features.push("punycode");
  if (/[^\x00-\x7f]/.test(host)) features.push("mixedScript");

  const hostIsLegit = BRANDS.some((b) => isLegitDomain(host, b));

  if (!hostIsLegit && !IP_HOST_RE.test(host) && !SHORTENERS.has(host)) {
    const tokens = hostTokens(host);
    const sldTokens = new Set(
      registrableDomain(sld)
        .split(/[.\-]/)
        .map((t) => t.toLowerCase())
        .filter(Boolean),
    );

    let brandOnUnrelated = false;
    let lookalike = false;
    for (const token of tokens) {
      const match = matchBrandToken(token);
      if (!match) continue;
      const inSld = sldTokens.has(token.toLowerCase());
      if (match.kind === "exact") {
        if (!isLegitDomain(host, match.brand)) {
          brandOnUnrelated = true;
          lookalikeBrand = match.brand.label;
          if (!inSld) features.push("brandOnUnrelatedDomain");
        }
      } else {
        lookalike = true;
        lookalikeBrand = match.brand.label;
      }
    }
    // A brand token inside the registrable domain itself (e.g. sbi-kyc.xyz)
    // still signals brand-on-unrelated-domain even if not a subdomain.
    if (brandOnUnrelated && !features.includes("brandOnUnrelatedDomain")) {
      features.push("brandOnUnrelatedDomain");
    }
    if (lookalike && !features.includes("lookalikeSpelling")) {
      features.push("lookalikeSpelling");
    }
  }

  return {
    raw: rawUrl,
    host: host || (parsed?.hostname ?? rawUrl),
    registrableDomain: sld || host,
    features: [...new Set(features)],
    lookalikeBrand,
  };
}

function upiClues(upiIds: string[], claimedIds: Set<string>): SourceClueCode[] {
  const clues: SourceClueCode[] = [];
  for (const id of upiIds) {
    const at = id.lastIndexOf("@");
    if (at < 0) continue;
    const handle = id.slice(at + 1).toLowerCase();
    const owners = brandsForUpiHandle(handle);
    if (owners.length === 0) {
      if (handle.startsWith("ok") && !clues.includes("upiUnknownHandle")) {
        clues.push("upiUnknownHandle");
      }
      continue;
    }
    const claimedBy = owners.some((o) => claimedIds.has(o.id));
    if (claimedIds.size > 0 && !claimedBy && !clues.includes("upiBrandMismatch")) {
      clues.push("upiBrandMismatch");
    }
  }
  return clues;
}

export interface SourceInput {
  senderHint: string | null;
  bodyText: string;
  urls: string[];
  phones: string[];
  upiIds: string[];
}

/**
 * Analyses sender and link clues. Never opens or fetches any URL — parses
 * only. A screenshot cannot prove who the real sender is; this is a
 * heuristic over what the message claims.
 */
export function analyzeSource(input: SourceInput): SourceAnalysis {
  const senderType = classifySender(input.senderHint);
  const claimedBrands = findClaimedBrands(input.bodyText);
  const claimedIds = new Set(claimedBrands.map((b) => b.id));

  const clueSet = new Set<SourceClueCode>();
  const urls = input.urls.map(urlFeatures);

  if (claimedBrands.length > 0) {
    if (senderType === "mobile" || senderType === "international" || senderType === "email") {
      clueSet.add("brandClaimOnPlainSender");
    } else if (senderType === "header" && input.senderHint) {
      const header = input.senderHint.toLowerCase();
      const headerMatches = claimedBrands.some((b) =>
        b.aliases.some((a) => header.includes(a.replace(/\s/g, "")) || header.includes(a)),
      );
      if (!headerMatches) clueSet.add("senderBrandMismatch");
    } else if (senderType === "unknown" && input.senderHint !== null) {
      clueSet.add("brandClaimOnPlainSender");
    }
  }

  if (senderType === "international") clueSet.add("internationalSender");
  if (senderType === "email") clueSet.add("emailSender");

  for (const url of urls) {
    for (const f of url.features) clueSet.add(f);
  }

  if (claimedBrands.length > 0 && input.phones.length > 0 && senderType !== "header") {
    clueSet.add("bankContactNumber");
  }

  for (const c of upiClues(input.upiIds, claimedIds)) clueSet.add(c);

  const clues = [...clueSet];
  const score = diminishingSum(clues.map((c) => CLUE_WEIGHTS[c]));

  return {
    score,
    senderType,
    clues,
    urls,
    claimedBrands: claimedBrands.map((b) => b.label),
    brandMismatch: clueSet.has("brandClaimOnPlainSender") || clueSet.has("senderBrandMismatch"),
  };
}
