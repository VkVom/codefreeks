import { z } from "zod";

export const REDACTION_TYPES = [
  "OTP",
  "PIN",
  "CVV",
  "PASSWORD",
  "CARD_NO",
  "AADHAAR",
  "ID_NUMBER",
  "PAN",
  "ACCOUNT_NO",
] as const;

export type RedactionType = (typeof REDACTION_TYPES)[number];

export const redactionTypeSchema = z.enum(REDACTION_TYPES);

/**
 * Zod mirror of contract/schema/redacted-message.v1.schema.json (schemaVersion 1).
 * `strictObject` reproduces `additionalProperties: false`.
 */
export const redactedMessageSchema = z.strictObject({
  schemaVersion: z.literal(1),
  bodyText: z.string(),
  senderHint: z.string().nullable(),
  receivedAtHint: z
    .strictObject({
      timeText: z.string().nullable(),
      dateLabel: z.string().nullable(),
      parsed: z.iso.datetime({ offset: true }).nullable(),
    })
    .nullable(),
  redactions: z.array(
    z.strictObject({
      type: redactionTypeSchema,
      count: z.number().int().min(1),
    }),
  ),
  extracted: z.strictObject({
    urls: z.array(z.url()),
    phones: z.array(z.string()),
    upiIds: z.array(z.string()),
    emails: z.array(z.email()),
    mentionedTimes: z.array(z.string()),
  }),
  ocrLanguage: z.enum(["en", "hi", "mixed", "unknown"]),
  ocrConfidence: z.number().min(0).max(1).nullable(),
  timestamp: z.iso.datetime({ offset: true }),
});

export type RedactedMessage = z.infer<typeof redactedMessageSchema>;
