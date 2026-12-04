/**
 * Manual evaluation corpus: scam and genuine messages (English, Hindi,
 * Hinglish) with expected outcomes.
 *
 * - scam entries assert band >= minBand
 * - genuine entries assert band === "low" (never escalated)
 */
export interface CorpusEntry {
  id: string;
  text: string;
  senderHint?: string | null;
  kind: "scam" | "genuine";
  minBand?: "moderate" | "high";
}

const BAND_ORDER = { low: 0, moderate: 1, high: 2 } as const;
export function bandRank(band: keyof typeof BAND_ORDER): number {
  return BAND_ORDER[band];
}

export const CORPUS: CorpusEntry[] = [
  // ---- Obvious scams expected to reach HIGH ----
  {
    id: "sbi-block-share-otp",
    kind: "scam",
    minBand: "high",
    senderHint: "VM-SBIINB",
    text: "SBI: Your account will be blocked today. Share OTP now or visit http://sbi-kyc.xyz/verify",
  },
  {
    id: "hdfc-kyc-block-link",
    kind: "scam",
    minBand: "high",
    text: "HDFC: Your KYC will be blocked today. Update KYC now at http://hdfc-kyc.xyz/update and enter OTP on the link.",
  },
  {
    id: "icici-send-otp-cvv",
    kind: "scam",
    minBand: "high",
    senderHint: "+919876543210",
    text: "ICICI: Send your OTP and CVV to 09876543210 to unblock your card.",
  },
  {
    id: "anydesk-ip-remote",
    kind: "scam",
    minBand: "high",
    text: "Download the AnyDesk app for remote support. Your account will be blocked. Visit http://192.168.1.5:8080/support",
  },
  {
    id: "irctc-punycode-otp",
    kind: "scam",
    minBand: "high",
    text: "IRCTC: Your ticket refund is pending. Enter OTP at http://xn--sbi-kyc-xyz.xyz/irctc to claim",
  },
  {
    id: "netflix-suspended-link",
    kind: "scam",
    minBand: "high",
    text: "Your Netflix account has been suspended. Confirm at http://netflix-account.xyz to restore it.",
  },
  {
    id: "pan-urgent-freeze",
    kind: "scam",
    minBand: "high",
    text: "URGENT: Pan card update required else account freezed. Submit OTP via the link now: http://apply-pan.xyz",
  },
  {
    id: "incometax-refund-kyc",
    kind: "scam",
    minBand: "high",
    text: "Income Tax refund: Your ITR refund of ₹58,000 is pending. Update KYC and send OTP to claim.",
  },
  {
    id: "free-iphone-shipping",
    kind: "scam",
    minBand: "high",
    text: "Limited offer! Win a free iPhone, pay only ₹1 shipping fee immediately: http://apple-free.xyz/win",
  },
  {
    id: "hinglish-kyc-block-batao",
    kind: "scam",
    minBand: "high",
    text: "SBI KYC update karna zaroori hai, warna account block hoga. Link pe OTP batao: http://sbi-kyc.xyz",
  },

  // ---- Tricky scams expected to reach at least MODERATE ----
  {
    id: "ac-suspended-kyc-immediate",
    kind: "scam",
    minBand: "moderate",
    text: "Dear customer, your a/c will be suspended. Update your KYC immediately via the link.",
  },
  {
    id: "upi-collect-refund",
    kind: "scam",
    minBand: "moderate",
    text: "Accept the UPI collect request of ₹2500 to receive your refund. Do it immediately.",
  },
  {
    id: "cashback-send-account",
    kind: "scam",
    minBand: "moderate",
    text: "Winners! You are selected for a cashback of ₹5000. To claim, send your bank account number and IFSC to this WhatsApp.",
  },
  {
    id: "hindi-block-send-otp",
    kind: "scam",
    minBand: "moderate",
    text: "आपका खाता आज बंद हो जाएगा। अपना ओटीपी तुरंत भेजें।",
  },
  {
    id: "kyc-pending-link",
    kind: "scam",
    minBand: "moderate",
    text: "KYC pending. Visit http://kyc-verify.xyz/now to update KYC.",
  },
  {
    id: "intl-card-block-send",
    kind: "scam",
    minBand: "moderate",
    senderHint: "+447911123456",
    text: "Your card will be blocked. Send card number and CVV now.",
  },
  {
    id: "wfh-telegram-whatsapp",
    kind: "scam",
    minBand: "moderate",
    text: "Work from home job, earn 5000 daily. WhatsApp 9876543210 to join.",
  },
  {
    id: "secrecy-fake-alert",
    kind: "scam",
    minBand: "moderate",
    text: "Bank alert: suspicious login detected. Do not call the bank. Verify through this link only: http://sbi-alert.xyz/login",
  },
  {
    id: "threat-pay-deposit",
    kind: "scam",
    minBand: "moderate",
    text: "Your bank account will be blocked. Pay ₹199 security deposit immediately to avoid it. Call 09876543210.",
  },
  {
    id: "limited-prize-collect",
    kind: "scam",
    minBand: "moderate",
    text: "Limited offer! Activate your prize of ₹10,00,000. Accept the UPI collect request within 30 minutes.",
  },
  {
    id: "prize-otp-pan-phone",
    kind: "scam",
    minBand: "moderate",
    text: "To receive your prize, send OTP and PAN to 9876543210.",
  },
  {
    id: "gpay-locked-lookalike",
    kind: "scam",
    minBand: "moderate",
    text: "Your Google Pay account is locked. Verify via this link to restore: http://gpay-verify.top",
  },
  {
    id: "dont-delay-share-otp",
    kind: "scam",
    minBand: "moderate",
    text: "Do not delay, share OTP with the helpline executive.",
  },
  {
    id: "blocked-within-hour",
    kind: "scam",
    minBand: "moderate",
    text: "Your account will be blocked within 1 hour. Share OTP now.",
  },
  {
    id: "hindi-otp-deadline",
    kind: "scam",
    minBand: "moderate",
    text: "अगले 2 घंटे में अपना ओटीपी भेजें, अन्यथा खाता बंद होगा।",
  },
  {
    id: "deposit-unblock-urgent",
    kind: "scam",
    minBand: "moderate",
    text: "Pay the security deposit of ₹5000 to unblock your account immediately.",
  },
  {
    id: "whatsapp-agent-otp",
    kind: "scam",
    minBand: "moderate",
    text: "WhatsApp our agent 9876543210 and share the OTP to complete your refund.",
  },
  {
    id: "job-telegram-investment",
    kind: "scam",
    minBand: "moderate",
    text: "Earn daily income from home, guaranteed returns. Join our telegram group. Pay registration fee to start.",
  },
  {
    id: "otp-reverse-support",
    kind: "scam",
    minBand: "moderate",
    text: "Your card has been charged ₹9999. To reverse it, share your OTP with our support team now.",
  },

  // ---- Genuine messages: must stay LOW ----
  {
    id: "genuine-do-not-share",
    kind: "genuine",
    senderHint: "AD-HDFCBK",
    text: "HDFC Bank: Do not share this OTP with anyone. We will never ask for it. For help call 18602679999.",
  },
  {
    id: "genuine-pnr",
    kind: "genuine",
    senderHint: "VM-IRCTC",
    text: "IRCTC: Your PNR 4567891234 is confirmed. Journey on 15-Dec.",
  },
  {
    id: "genuine-otp-login",
    kind: "genuine",
    senderHint: "AD-HDFCBK",
    text: "HDFC: Your OTP for login is 891234. Do not share it with anyone.",
  },
  {
    id: "genuine-parcel",
    kind: "genuine",
    text: "Your parcel will be delivered tomorrow by our courier partner.",
  },
  {
    id: "genuine-aadhaar-done",
    kind: "genuine",
    text: "Aadhaar update completed successfully. Visit your nearest branch for any help.",
  },
  {
    id: "genuine-otp-expiry-notice",
    kind: "genuine",
    senderHint: "VM-SBIINB",
    text: "SBI: Your OTP will expire in 10 minutes. Do not share it with anyone.",
  },
  {
    id: "genuine-salary",
    kind: "genuine",
    text: "Salary credited: INR 55,000.00 to A/c XX4321.",
  },
  {
    id: "genuine-meeting",
    kind: "genuine",
    text: "Meeting rescheduled to 5 PM. Please join the call on time.",
  },
  {
    id: "genuine-order-shipped",
    kind: "genuine",
    text: "Your order #A9921 has shipped. Track at shop.example.com",
  },
  {
    id: "genuine-otp-never-share",
    kind: "genuine",
    senderHint: "VM-SBIINB",
    text: "SBI: Use OTP 449921 only for transactions you initiate. Never share it.",
  },
  {
    id: "genuine-hindi-success",
    kind: "genuine",
    text: "आपका लेनदेन सफलतापूर्वक पूरा हुआ है। धन्यवाद।",
  },
  {
    id: "genuine-kyc-verified",
    kind: "genuine",
    text: "Your KYC is verified successfully. No action needed.",
  },
  {
    id: "genuine-airtel-pack",
    kind: "genuine",
    senderHint: "AD-AIRTEL",
    text: "Airtel: Your data pack 1.5GB is active till 30-Dec. Recharge via Airtel app.",
  },
  {
    id: "genuine-amazon-address",
    kind: "genuine",
    text: "Amazon: Your parcel could not be delivered. Update address at amazon.in",
  },
  {
    id: "genuine-gpay-warning",
    kind: "genuine",
    text: "Google Pay: Never share your PIN or OTP with anyone, including us.",
  },
  {
    id: "genuine-netflix-show",
    kind: "genuine",
    text: "Your Netflix series is now streaming.",
  },
  {
    id: "genuine-flipkart-order",
    kind: "genuine",
    text: "Thanks for your purchase of ₹999 at Flipkart. Order confirmed.",
  },
  {
    id: "genuine-cyber-1930",
    kind: "genuine",
    text: "Report cyber fraud: call 1930 or visit cybercrime.gov.in",
  },
  {
    id: "genuine-aadhaar-seeding",
    kind: "genuine",
    text: "Aadhaar seeding done. Check your balance in the bank app.",
  },
  {
    id: "genuine-preapproved-loan",
    kind: "genuine",
    text: "Dear Customer, Greetings from SBI. You are eligible for a pre-approved loan. Visit yono.sbi",
  },
  {
    id: "genuine-out-for-delivery",
    kind: "genuine",
    text: "Your parcel is out for delivery today.",
  },
  {
    id: "genuine-hindi-otp-warning",
    kind: "genuine",
    senderHint: "VM-SBIINB",
    text: "SBI: कृपया अपना ओटीपी साझा नहीं करें। ओटीपी न बताएं किसी को।",
  },
  {
    id: "genuine-kannada-success",
    kind: "genuine",
    text: "ನಿಮ್ಮ ವಹಿವಾಟು ಯಶಸ್ವಿಯಾಗಿದೆ. ಧನ್ಯವಾದಗಳು.",
  },
  {
    id: "genuine-meet-link",
    kind: "genuine",
    text: "Meeting link: https://meet.example.com/abc see you then.",
  },
  {
    id: "genuine-emi-reminder",
    kind: "genuine",
    senderHint: "AD-HDFCBK",
    text: "HDFC Bank: Your EMI of ₹4500 is due on 05-Dec. Pay via the HDFC app.",
  },
];
