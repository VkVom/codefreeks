import {
  diminishingSum,
  type MessageAnalysis,
  type RuleFamilyId,
  type RuleTrigger,
} from "./types";

interface PatternSpec {
  re: RegExp;
  /**
   * Suppression for genuine safety wording, e.g. "do not share this OTP
   * with anyone". `before`/`after` require the marker to be adjacent to
   * the match; `inside` inspects the matched span itself.
   */
  negate?: { where: "before" | "after" | "inside"; re: RegExp };
  /** Extra suppression when the marker falls inside the matched span. */
  negateInside?: RegExp;
}

/** Marker must sit immediately before the match: "…do not |share …". */
const NEGATE_BEFORE = /(?:do\s+not|don'?t|dont|never|no\s+need\s+to|नहीं|मत|कभी\s+नहीं)\s*$/i;
/** Marker must start the text immediately after the match. */
const NEGATE_AFTER_HINDI = /^\s*(?:नहीं|मत|न\s+करें|कभी)/;
/** Marker inside the matched span ("otp … never share"). */
const NEGATE_INSIDE = /(?:\bdo\s+not\b|\bnever\b|\bdon'?t\b|\bdont\b)/i;

export const FAMILY_WEIGHTS: Record<RuleFamilyId, number> = {
  asksForSecrets: 40,
  remoteAccess: 40,
  threat: 20,
  urgency: 15,
  prize: 25,
  kyc: 20,
  paymentPressure: 20,
  authority: 20,
  secrecy: 15,
  jobScam: 25,
  unknownCta: 10,
};

const SECRET_NOUNS =
  "otp|one[\\s-]?time\\s+password|passcode|verification\\s+code|security\\s+code|login\\s+code|registration\\s+code|authentication\\s+code|transaction\\s+code|atm\\s+pin|upi\\s+pin|mpin|pin|cvv2?|password|net\\s+banking\\s+(?:id|password)|card\\s+number|account\\s+number|expiry\\s+date";

const RULE_PATTERNS: Record<RuleFamilyId, PatternSpec[]> = {
  asksForSecrets: [
    // Strong verb before the secret ("share your OTP")
    {
      re: new RegExp(
        `\\b(?:share|send|submit|reply\\s+with|provide|give|reveal|tell|disclose)\\b[^.!?\\n]{0,45}\\b(?:${SECRET_NOUNS})\\b`,
        "gi",
      ),
      negate: { where: "before", re: NEGATE_BEFORE },
    },
    // Secret before the verb ("OTP batao", "otp share karo")
    {
      re: new RegExp(
        `\\b(?:${SECRET_NOUNS})\\b[^.!?\\n]{0,30}\\b(?:share|send|batao|bataye|bataiye|bhejo|batana|reveal)\\b`,
        "gi",
      ),
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    // "enter/type your OTP at this link" — link context makes it phishing
    {
      re: new RegExp(
        `\\b(?:enter|type)\\b[^.!?\\n]{0,40}\\b(?:${SECRET_NOUNS})\\b[^.!?\\n]{0,60}\\b(?:link|website|web\\s+site|page|url|site)\\b`,
        "gi",
      ),
    },
    // Hindi: secret before verb ("ओटीपी साझा करें") — genuine Hindi warnings
    // put नहीं/मत right after the verb.
    {
      re: /(?:ओटीपी|ओ\.टी\.पी\.|पासवर्ड|पिन|सीवीवी)\s*(?:कोड)?[^।.!?\n]{0,20}(?:साझा(?:\s*करें)?|भेजें|भेजिए|बताएं|बताइए|शेयर(?:\s*करें)?|दीजिए|दें)/gi,
      negate: { where: "after", re: NEGATE_AFTER_HINDI },
      negateInside: /(?:मत|नहीं|\sन\s)/,
    },
    // Hindi: verb before secret ("साझा करें अपना ओटीपी")
    {
      re: /(?:साझा|भेज|शेयर|बताइए|बताएं)\s*(?:करें|कीजिए|दें)?[^।.!?\n]{0,20}(?:ओटीपी|ओ\.टी\.पी\.|पिन|पासवर्ड)/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: /(?:मत|नहीं|न\s+करें)/,
    },
    // Hinglish written in Latin script
    {
      re: /\b(?:otp|pin|password|cvv)\s*(?:karo|kar do|kar do na|bata do|bhej do|send karo|share karo)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
    },
  ],
  remoteAccess: [
    {
      re: /\b(?:anydesk|teamviewer|ultraview|ultra\s+viewer|logmein|ammyy|rustdesk|vnc|screen\s+share|screen\s+sharing|remote\s+(?:access|desktop|control|support)|quick\s+support)\b/gi,
    },
    {
      re: /\b(?:install|download|kholiye|kholo)\b[^.!?\n]{0,50}\b(?:app|application)\b[^.!?\n]{0,60}\b(?:remote|support|control|screen|share)\b/gi,
    },
    // RBI/CERT-In advisories describe KYC and e-Challan lures that push APKs from message links.
    {
      re: /\b(?:install|download|open)\b[^.!?\n]{0,70}\b(?:apk|application\s+file)\b[^.!?\n]{0,80}\b(?:link|whatsapp|sms|telegram|website|browser|outside\s+(?:the\s+)?(?:google\s+)?play\s+store)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /\b(?:link|whatsapp|sms|telegram|website)\b[^.!?\n]{0,60}\b(?:apk|application\s+file)\b[^.!?\n]{0,70}\b(?:install|download|open)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /(?:एपीके|APK)[^।.!?\n]{0,60}(?:लिंक|व्हाट्सऐप|एसएमएस)[^।.!?\n]{0,60}(?:डाउनलोड|इंस्टॉल|खोलें)|(?:डाउनलोड|इंस्टॉल)[^।.!?\n]{0,50}(?:एपीके|APK)[^।.!?\n]{0,60}(?:लिंक|व्हाट्सऐप|एसएमएस)/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
    },
  ],
  threat: [
    {
      re: /\b(?:account|ac|a\/c|bank\s+account|sim(?:\s*card)?|mobile\s+number|kyc|connection)\s+(?:will\s+be|is\s+being|has\s+been|shall\s+be|been)?\s*(?:block(?:ed|ing)?|suspended|closed|freez(?:e|ed|ing)|deactivated|disabled|blacklisted|disconnected)\b/gi,
    },
    {
      re: /\b(?:legal\s+(?:action|case)|criminal\s+(?:case|charges)|police\s+(?:action|case|report|raid)|fir\s+(?:will\s+be\s+)?filed|arrest(?:ed|ing)?|court\s+(?:case|order)|imprison(?:ed|ment)?|jail)\b/gi,
    },
    {
      re: /\b(?:number\s+will\s+be\s+(?:blocked|deactivated)|account\s+will\s+be\s+(?:blocked|closed))\b/gi,
    },
    {
      re: /\b(?:electricity|power|gas|water|broadband)\s+(?:connection\s+)?(?:will\s+be\s+|is\s+being\s+)?(?:disconnected|cut\s+off|suspended|stopped)\b|\b(?:disconnect|cut\s+off|suspend)\b[^.!?\n]{0,45}\b(?:electricity|power|gas|water|broadband)\b/gi,
    },
    {
      re: /(?:खाता|अकाउंट)\s+(?:बंद|ब्लॉक|निलंबित)|(?:कानूनी|लीगल)\s+कार्रवाई|गिरफ्तार|(?:एफ़आईआर|एफआईआर)\s+(?:दर्ज|लग)/gi,
    },
  ],
  urgency: [
    { re: /\bwithin\s+(?:the\s+next\s+)?\d+\s*(?:hours?|hrs?|minutes?|mins?|days?)\b/gi },
    { re: /\b(?:by|before)\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b/gi },
    {
      re: /\b(?:today\s+only|aaj\s+hi|last\s+(?:date|day|warning)|immediate(?:ly)?|asap|urgent(?:ly)?|time\s+limit|expire[sd]?\s+(?:today|soon|in\s+\d+)|valid\s+(?:till|until)|expires?\s+in\s+\d+)\b/gi,
    },
    { re: /\b\d+\s*(?:hours?|hrs?|minutes?|mins?)\s+(?:left|remaining|only)\b/gi },
  ],
  prize: [
    {
      re: /\b(?:lottery|jackpot|lotto|lucky\s+draw|winner|prize\b|you\s+(?:have\s+)?(?:won|been\s+selected)|selected\s+for|you\s+won)\b/gi,
    },
    { re: /\b(?:won|win|winning|wins)\s+(?:a\s+)?(?:free\s+)?(?:iphone|car|laptop|prize|gift|holiday|samsung|oneplus)\b/gi },
    { re: /\b(?:won|win)\s+(?:₹|rs\.?|inr)\s?\d/gi },
    { re: /\b(?:refund|cashback)\b[^.!?\n]{0,40}\b(?:click|claim|verify|receive|visit|open|form)\b/gi },
    { re: /(?:लॉटरी|इनाम|विजेता|जीत(?:ा|े)?\s*है|कैशबैक\s+प्राप्त)/gi },
  ],
  kyc: [
    {
      re: /\b(?:update|renew|verify|complete|reactivate|validate)\s+(?:your\s+|the\s+)?(?:kyc|k\.y\.c\.?|aadhaar|aadhar|know\s+your\s+customer)\b/gi,
    },
    {
      re: /\b(?:kyc|k\.y\.c\.?)\s+(?:update|pending|expired|verify|verification|required|blocked|incomplete|will\s+be)\b/gi,
    },
    { re: /\bkyc\b[^.!?\n]{0,40}\b(?:now|today|immediately|urgent|blocked)\b/gi },
    { re: /\b(?:pan\s+card\s+update|update\s+(?:your\s+|the\s+)?pan(?:\s+card)?|pan\s+card\s+(?:required|pending|blocked|verify))\b/gi },
    { re: /(?:केवाईसी|के-वाई-सी)\s*(?:अपडेट|सत्यापन|पूर्ण|अपडेट\s+करें|सत्यापित)?\s*(?:करें|अब|अभी|पेंडिंग)?/gi },
  ],
  paymentPressure: [
    {
      re: /\b(?:pay|transfer|deposit|send)\b[^.!?\n]{0,40}\b(?:small\s+fee|nominal\s+fee|processing\s+fee|shipping\s+fee|service\s+charge|security\s+deposit|registration\s+fee|advance\s+fee|refundable\s+(?:amount|fee)|gst|tax\s+(?:amount|charge)|first\s+(?:payment|installment)|amount\s+of\s+₹)/gi,
    },
    { re: /\b(?:accept|approve)\b[^.!?\n]{0,30}\b(?:upi|collect|payment)\s+(?:request|req)\b/gi },
    { re: /\b(?:upi|collect)\s+(?:payment\s+)?request\b[^.!?\n]{0,40}\b(?:accept|approve|pay|karo)\b/gi },
    {
      re: /\bscan\b[^.!?\n]{0,35}\bqr(?:\s+code)?\b[^.!?\n]{0,60}\b(?:to\s+)?(?:receive|get|claim|collect)\b[^.!?\n]{0,35}\b(?:money|payment|refund|cashback)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /\b(?:receive|get|claim|collect)\b[^.!?\n]{0,35}\b(?:money|payment|refund|cashback)\b[^.!?\n]{0,60}\bscan\b[^.!?\n]{0,30}\bqr(?:\s+code)?\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /\b(?:transfer|send|deposit|pay)\b[^.!?\n]{0,45}\b(?:to\s+(?:a\s+)?)?(?:safe|secure|verification|holding)\s+(?:bank\s+)?account\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /\b(?:parcel|package|courier|delivery|shipment)\b[^.!?\n]{0,70}\b(?:held|detained|stuck|customs|redelivery|address\s+correction)\b[^.!?\n]{0,70}\b(?:fee|charge|pay|payment|release|click|link)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /\b(?:pay|transfer|deposit)\b[^.!?\n]{0,55}\b(?:parcel|package|courier|delivery|customs|redelivery)\b[^.!?\n]{0,45}\b(?:fee|charge|release|address)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /(?:QR|क्यूआर)(?:\s+कोड)?[^।.!?\n]{0,35}(?:स्कैन|स्कैन करें)[^।.!?\n]{0,55}(?:पैसे|रिफ़ंड|भुगतान|राशि)[^।.!?\n]{0,20}(?:पाने|प्राप्त|लेने)|(?:पैसे|रिफ़ंड|भुगतान|राशि)[^।.!?\n]{0,40}(?:पाने|प्राप्त|लेने)[^।.!?\n]{0,45}(?:QR|क्यूआर)[^।.!?\n]{0,20}(?:स्कैन|स्कैन करें)/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
    },
    { re: /(?:छोटी|मामूली|नाममात्र)\s+(?:राशि|फ़ीस|शुल्क)|(?:शुल्क|फ़ीस)\s+(?:भरें|जमा)|(?:यूपीआई|UPI)\s+(?:कलेक्ट|रिक्वेस्ट)\s+(?:स्वीकार|स्वीकारें|करें)/gi },
  ],
  authority: [
    {
      re: /\b(?:rbi|reserve\s+bank|income\s+tax|customs?|enforcement\s+directorate|\bed\b\s+department|trai|sebi|gst\s+council|cyber\s+(?:crime\s+)?cell|home\s+ministry|department\s+of\s+telecommunication|reserve\s+bank\s+of\s+india)\b/gi,
    },
    { re: /(?:आरबीआई|आयकर|विभाग|प्रवर्तन|पुलिस\s+(?:कार्रवाई|विभाग))/gi },
  ],
  secrecy: [
    {
      re: /\b(?:do\s+not\s+(?:tell|inform|let|mention)|don'?t\s+(?:tell|inform|let|mention)|keep\s+(?:this\s+)?(?:secret|confidential)|strictly\s+confidential|no\s+(?:telling|informing)|do\s+not\s+call\s+the\s+bank|don'?t\s+call\s+the\s+bank|between\s+(?:us|you\s+and\s+me)\s+only)\b/gi,
    },
    {
      re: /(?:किसी\s+को\s+(?:मत|नहीं|न\s)\s+बताएं|गुप्त\s+रखें|(?:मत|नहीं)\s+बताएं)|kisi\s+ko\s+mat\s+batana|secret\s+rakho|bank\s+ko\s+mat\s+batao/gi,
    },
  ],
  jobScam: [
    {
      re: /\b(?:part[-\s]?time\s+job|full[-\s]?time\s+job|work\s+from\s+home(?:\s+job)?|daily\s+(?:earnings?|income)|easy\s+(?:money|income)|earn\s+(?:₹|rs\.?|inr)\s?\d|monthly\s+income|guaranteed\s+(?:income|returns?)|data\s+entry\s+job|like\s+and\s+(?:earn|subscribe)|join\s+(?:our\s+)?(?:telegram|whatsapp|wp)\s+(?:group|channel)|investment\s+(?:plan|scheme|opportunity))\b/gi,
    },
    {
      re: /\b(?:recharge|top\s+up|deposit)\b[^.!?\n]{0,55}\b(?:wallet|task\s+account|work\s+account)\b[^.!?\n]{0,60}\b(?:unlock|withdraw|release|commission|earnings?|tasks?)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    {
      re: /\b(?:pay|deposit|recharge|top\s+up)\b[^.!?\n]{0,55}\b(?:to\s+)?(?:unlock|withdraw|release)\b[^.!?\n]{0,50}\b(?:task\s+)?(?:earnings?|commission|wallet|profit)\b/gi,
      negate: { where: "before", re: NEGATE_BEFORE },
      negateInside: NEGATE_INSIDE,
    },
    { re: /(?:घर\s+बैठे\s+कमाई|आसान\s+काम|मासिक\s+आय|टेलीग्राम\s+ग्रुप\s+जॉइन)|ghar\s+baithe\s+kamai/gi },
  ],
  unknownCta: [
    { re: /\b(?:call|whatsapp|sms|contact|dial)\b[^.!?\n]{0,25}\b(?:number|no\.?)\b/gi },
    { re: /\bnumber\s+pe\s+(?:call|whatsapp|sms|karein|karo)\b/gi },
    { re: /\b(?:call|dial|whatsapp|sms|contact)\s+(?:now\s+)?(?:on\s+)?\+?\d[\d\s-]{6,}\d\b/gi },
  ],
};

// Urgency can also come from extracted deadline phrases ("within 2 hours")
const DEADLINE_PHRASE = /^(?:within|by|before)\s|\d+\s*(?:hours?|hrs?|minutes?|mins?)/i;

function quoteAt(text: string, index: number, length: number): string {
  const start = Math.max(0, index - 20);
  const end = Math.min(text.length, index + length + 20);
  let q = text.slice(start, end).replace(/\s+/g, " ").trim();
  if (start > 0) q = `…${q}`;
  if (end < text.length) q = `${q}…`;
  return q;
}

function firstMatch(text: string, spec: PatternSpec): { quote: string } | null {
  spec.re.lastIndex = 0;
  let m: RegExpExecArray | null;
  while ((m = spec.re.exec(text)) !== null) {
    if (m[0].length === 0) break;
    const idx = m.index;
    const len = m[0].length;
    if (spec.negateInside && spec.negateInside.test(m[0])) continue;
    if (spec.negate) {
      if (spec.negate.where === "before") {
        const window = text.slice(Math.max(0, idx - 30), idx);
        if (spec.negate.re.test(window)) continue;
      } else if (spec.negate.where === "after") {
        const window = text.slice(idx + len, idx + len + 25);
        if (spec.negate.re.test(window)) continue;
      } else {
        if (spec.negate.re.test(m[0])) continue;
      }
    }
    return { quote: quoteAt(text, idx, len) };
  }
  return null;
}

export interface MessageInput {
  bodyText: string;
  mentionedTimes: string[];
}

/**
 * Rule-family message analyser. Each family fires at most once; the quoted
 * evidence is drawn from the redacted text. Patterns cover English, Hindi
 * and Hinglish (Kannada is added with the OCR phase).
 */
export function analyzeMessage(input: MessageInput): MessageAnalysis {
  const triggers: RuleTrigger[] = [];

  for (const family of Object.keys(RULE_PATTERNS) as RuleFamilyId[]) {
    let found: string | null = null;
    for (const spec of RULE_PATTERNS[family]) {
      const hit = firstMatch(input.bodyText, spec);
      if (hit) {
        found = hit.quote;
        break;
      }
    }
    if (family === "urgency" && !found) {
      const deadline = input.mentionedTimes.find((p) => DEADLINE_PHRASE.test(p));
      if (deadline) found = quoteAt(input.bodyText, input.bodyText.indexOf(deadline), deadline.length);
    }
    if (found !== null) {
      triggers.push({ family, weight: FAMILY_WEIGHTS[family], quote: found });
    }
  }

  const score = diminishingSum(triggers.map((t) => t.weight));
  return { score, triggers };
}
