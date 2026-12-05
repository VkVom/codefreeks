export interface Brand {
  id: string;
  label: string;
  aliases: string[];
  domains: string[];
  upiHandles: string[];
}

/**
 * Maintained brand list for look-alike detection. Domains are the official
 * ones; anything else that borrows a brand name is treated as unrelated.
 */
export const BRANDS: Brand[] = [
  {
    id: "sbi",
    label: "SBI",
    aliases: ["sbi", "sbin", "sbinb", "statebank", "sbi bank", "sbi card", "sbicard"],
    domains: ["sbi.co.in", "onlinesbi.sbi", "sbicard.com", "yono.sbi"],
    upiHandles: ["oksbi", "sbi"],
  },
  {
    id: "hdfc",
    label: "HDFC Bank",
    aliases: ["hdfc", "hdfcbank", "hdfc bank"],
    domains: ["hdfcbank.com", "hdfc.bank.in", "hdfcbank.net"],
    upiHandles: ["okhdfcbank", "hdfcbank"],
  },
  {
    id: "icici",
    label: "ICICI Bank",
    aliases: ["icici", "icicibank", "icici bank"],
    domains: ["icicibank.com", "icici.com"],
    upiHandles: ["okicici", "icici"],
  },
  {
    id: "axis",
    label: "Axis Bank",
    aliases: ["axis", "axisbank", "axis bank"],
    domains: ["axisbank.com", "axisbank.co.in"],
    upiHandles: ["okaxis", "axis"],
  },
  {
    id: "kotak",
    label: "Kotak",
    aliases: ["kotak", "kotakbank", "kotak mahindra"],
    domains: ["kotak.com", "kotakbank.in"],
    upiHandles: ["okkotak", "kotak"],
  },
  {
    id: "yes",
    label: "Yes Bank",
    aliases: ["yesbank", "yes bank"],
    domains: ["yesbank.in", "yesbankltd.com"],
    upiHandles: ["yesbank"],
  },
  {
    id: "pnb",
    label: "PNB",
    aliases: ["pnb", "pnb bank", "punjab national"],
    domains: ["pnb.net.in", "pnb.co.in"],
    upiHandles: ["okpnb", "pnb"],
  },
  {
    id: "bob",
    label: "Bank of Baroda",
    aliases: ["bank of baroda", "bob", "baroda"],
    domains: ["bankofbaroda.co.in", "bobibanking.com"],
    upiHandles: ["okbob", "bob"],
  },
  {
    id: "canara",
    label: "Canara Bank",
    aliases: ["canara", "canara bank"],
    domains: ["canarabank.com", "canarabank.in"],
    upiHandles: ["okcanara", "canara"],
  },
  {
    id: "union",
    label: "Union Bank",
    aliases: ["union bank", "unionbank"],
    domains: ["unionbankofindia.co.in", "unionbankonline.co.in"],
    upiHandles: ["okunion", "unionbank"],
  },
  {
    id: "paytm",
    label: "Paytm",
    aliases: ["paytm"],
    domains: ["paytm.com", "paytm.in"],
    upiHandles: ["paytm", "paytmaxis", "ptm"],
  },
  {
    id: "phonepe",
    label: "PhonePe",
    aliases: ["phonepe", "phone pe", "phonepe"],
    domains: ["phonepe.com"],
    upiHandles: ["ybl", "ibl"],
  },
  {
    id: "gpay",
    label: "Google Pay",
    aliases: ["google pay", "gpay", "googlepay"],
    domains: ["pay.google.com", "googlepay.com"],
    upiHandles: ["okaxis", "apl", "okicici", "oksbi", "okhdfcbank"],
  },
  {
    id: "whatsapp",
    label: "WhatsApp",
    aliases: ["whatsapp", "whats app"],
    domains: ["whatsapp.com", "whatsapp.net"],
    upiHandles: [],
  },
  {
    id: "amazon",
    label: "Amazon",
    aliases: ["amazon", "amazon pay", "amazonpay"],
    domains: ["amazon.in", "amazon.com", "amazonpay.in"],
    upiHandles: ["amazonpay"],
  },
  {
    id: "flipkart",
    label: "Flipkart",
    aliases: ["flipkart"],
    domains: ["flipkart.com"],
    upiHandles: [],
  },
  {
    id: "indiapost",
    label: "India Post",
    aliases: ["india post", "indiapost", "indian post", "speed post"],
    domains: ["indiapost.gov.in", "indiapost.nic.in"],
    upiHandles: [],
  },
  {
    id: "digilocker",
    label: "DigiLocker",
    aliases: ["digilocker", "digi locker"],
    domains: ["digilocker.gov.in"],
    upiHandles: [],
  },
  {
    id: "uidai",
    label: "UIDAI",
    aliases: ["uidai", "aadhaar", "aadhar", "uidai gov"],
    domains: ["uidai.gov.in", "myaadhaar.uidai.gov.in"],
    upiHandles: [],
  },
  {
    id: "incometax",
    label: "Income Tax Department",
    aliases: ["income tax", "incometax", "itr", "income tax dept"],
    domains: ["incometax.gov.in", "indiafilings.com"],
    upiHandles: [],
  },
  {
    id: "rbi",
    label: "RBI",
    aliases: ["rbi", "reserve bank", "rbi bank"],
    domains: ["rbi.org.in"],
    upiHandles: [],
  },
  {
    id: "trai",
    label: "TRAI",
    aliases: ["trai"],
    domains: ["trai.gov.in"],
    upiHandles: [],
  },
  {
    id: "irctc",
    label: "IRCTC",
    aliases: ["irctc"],
    domains: ["irctc.co.in", "irctc.in"],
    upiHandles: [],
  },
  {
    id: "airtel",
    label: "Airtel",
    aliases: ["airtel"],
    domains: ["airtel.in", "airtel.com"],
    upiHandles: [],
  },
  {
    id: "jio",
    label: "Jio",
    aliases: ["jio", "reliance jio"],
    domains: ["jio.com", "myjio.com"],
    upiHandles: [],
  },
  {
    id: "netflix",
    label: "Netflix",
    aliases: ["netflix"],
    domains: ["netflix.com"],
    upiHandles: [],
  },
];

const SECOND_LEVEL_PUBLIC_SUFFIXES = new Set([
  "co",
  "com",
  "org",
  "net",
  "gov",
  "ac",
  "edu",
  "firm",
  "gen",
  "ind",
  "mil",
  "nic",
  "res",
  "web",
  "me",
  "ai",
]);

/**
 * Naive registrable-domain calculation (second-level + TLD, with common
 * Indian/UK-style public suffixes folded in). Good enough for feature
 * detection; not a full Public Suffix List implementation.
 */
export function registrableDomain(host: string): string {
  const labels = host.toLowerCase().replace(/^www\./, "").split(".").filter(Boolean);
  if (labels.length <= 2) return labels.join(".");
  const secondLast = labels[labels.length - 2];
  if (SECOND_LEVEL_PUBLIC_SUFFIXES.has(secondLast)) {
    return labels.slice(-3).join(".");
  }
  return labels.slice(-2).join(".");
}

export function normalizeHost(host: string): string {
  return host.toLowerCase().replace(/^www\./, "").replace(/:\d+$/, "");
}

export function isLegitDomain(host: string, brand: Brand): boolean {
  const h = normalizeHost(host);
  return brand.domains.some((d) => h === d || h.endsWith(`.${d}`));
}

/** Levenshtein distance with early exit above max. */
export function levenshtein(a: string, b: string, max = 4): number {
  if (Math.abs(a.length - b.length) > max) return max + 1;
  const prev = new Array<number>(b.length + 1);
  const curr = new Array<number>(b.length + 1);
  for (let j = 0; j <= b.length; j++) prev[j] = j;
  for (let i = 1; i <= a.length; i++) {
    curr[0] = i;
    let rowMin = curr[0];
    for (let j = 1; j <= b.length; j++) {
      const cost = a.charCodeAt(i - 1) === b.charCodeAt(j - 1) ? 0 : 1;
      curr[j] = Math.min(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost);
      if (curr[j] < rowMin) rowMin = curr[j];
    }
    if (rowMin > max) return max + 1;
    for (let j = 0; j <= b.length; j++) prev[j] = curr[j];
  }
  return prev[b.length];
}

export interface BrandTokenMatch {
  kind: "exact" | "lookalike";
  brand: Brand;
  token: string;
}

/** Finds brand references (exact or edit-distance look-alikes) in a token. */
export function matchBrandToken(token: string): BrandTokenMatch | null {
  const t = token.toLowerCase();
  if (t.length < 3) return null;
  for (const brand of BRANDS) {
    for (const alias of brand.aliases) {
      if (t === alias) return { kind: "exact", brand, token };
    }
  }
  if (t.length < 4) return null;
  for (const brand of BRANDS) {
    for (const alias of brand.aliases) {
      if (alias.length < 5) continue;
      const tolerance = alias.length <= 6 ? 1 : 2;
      if (levenshtein(t, alias, tolerance) <= tolerance) {
        return { kind: "lookalike", brand, token };
      }
    }
  }
  return null;
}

/** Splits a host into searchable tokens (labels, hyphen parts). */
export function hostTokens(host: string): string[] {
  const tokens: string[] = [];
  for (const label of host.split(".")) {
    for (const part of label.split(/[-_]/)) {
      if (part.length >= 3) tokens.push(part);
    }
  }
  return tokens;
}

/** Finds which brand (if any) a message claims to speak for. */
export function findClaimedBrands(text: string): Brand[] {
  const lower = text.toLowerCase();
  const found = new Map<string, Brand>();
  for (const brand of BRANDS) {
    for (const alias of brand.aliases) {
      const re = new RegExp(
        `(^|[^a-z0-9])${alias.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}([^a-z0-9]|$)`,
        "i",
      );
      if (re.test(lower)) {
        found.set(brand.id, brand);
        break;
      }
    }
  }
  return [...found.values()];
}

export function brandsForUpiHandle(handle: string): Brand[] {
  const h = handle.toLowerCase();
  return BRANDS.filter((brand) => brand.upiHandles.some((x) => x === h));
}
