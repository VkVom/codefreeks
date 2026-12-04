import { z } from "zod";
import { redactedMessageSchema } from "@/lib/contract";

export const MAX_TEXT_CHARS = 5000;
export const MAX_BODY_CHARS = 6000;

export const localeSchema = z.enum(["en", "hi", "kn"]);

export const analyzeTextInputSchema = z.object({
  text: z.string().min(1).max(MAX_TEXT_CHARS),
  senderHint: z.string().max(64).nullable().optional(),
});

export const createScanInputSchema = z.object({
  message: redactedMessageSchema.extend({
    bodyText: z.string().min(1).max(MAX_BODY_CHARS),
  }),
  uiLanguage: localeSchema.optional(),
});

export const scanIdSchema = z
  .string()
  .min(10)
  .max(64)
  .regex(/^[A-Za-z0-9_-]+$/, "invalid id characters");

export type AnalyzeTextInput = z.infer<typeof analyzeTextInputSchema>;
export type CreateScanInput = z.infer<typeof createScanInputSchema>;
