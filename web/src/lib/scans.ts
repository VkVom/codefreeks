import { randomBytes } from "node:crypto";
import { prisma } from "./prisma";
import type { RedactedMessage } from "./contract";
import type { AnalysisResult } from "@/engine/types";

export const SCAN_TTL_MS = 24 * 60 * 60 * 1000;

/** 24 random bytes, URL-safe — unguessable, acts as the access key. */
export function newScanId(): string {
  return randomBytes(24).toString("base64url");
}

export interface ScanRecord {
  id: string;
  createdAt: Date;
  expiresAt: Date;
  schemaVersion: number;
  uiLanguage: string;
  message: RedactedMessage;
  result: AnalysisResult;
}

export async function createScanRecord(input: {
  message: RedactedMessage;
  result: AnalysisResult;
  uiLanguage: string;
}): Promise<{ id: string; createdAt: Date; expiresAt: Date }> {
  const now = new Date();
  const expiresAt = new Date(now.getTime() + SCAN_TTL_MS);
  // Opportunistic cleanup of expired rows on each write.
  await prisma.scan.deleteMany({ where: { expiresAt: { lt: now } } });
  const id = newScanId();
  await prisma.scan.create({
    data: {
      id,
      createdAt: now,
      expiresAt,
      schemaVersion: input.message.schemaVersion,
      payload: JSON.stringify(input.message),
      result: JSON.stringify(input.result),
      uiLanguage: input.uiLanguage,
    },
  });
  return { id, createdAt: now, expiresAt };
}

export async function getRecentScanRecords(limit = 30): Promise<ScanRecord[]> {
  const now = new Date();
  await prisma.scan.deleteMany({ where: { expiresAt: { lte: now } } });
  const rows = await prisma.scan.findMany({
    where: { expiresAt: { gt: now } },
    orderBy: { createdAt: "desc" },
    take: Math.min(50, Math.max(1, limit)),
  });
  return rows.flatMap((scan) => {
    const message = safeParse<RedactedMessage>(scan.payload);
    const result = safeParse<AnalysisResult>(scan.result);
    return message && result
      ? [{
          id: scan.id,
          createdAt: scan.createdAt,
          expiresAt: scan.expiresAt,
          schemaVersion: scan.schemaVersion,
          uiLanguage: scan.uiLanguage,
          message,
          result,
        }]
      : [];
  });
}

export async function getScanRecord(id: string): Promise<ScanRecord | null> {
  const scan = await prisma.scan.findUnique({ where: { id } });
  if (!scan) return null;
  if (scan.expiresAt.getTime() <= Date.now()) {
    await prisma.scan.deleteMany({ where: { id } });
    return null;
  }
  const message = safeParse<RedactedMessage>(scan.payload);
  const result = safeParse<AnalysisResult>(scan.result);
  if (!message || !result) return null;
  return {
    id: scan.id,
    createdAt: scan.createdAt,
    expiresAt: scan.expiresAt,
    schemaVersion: scan.schemaVersion,
    uiLanguage: scan.uiLanguage,
    message,
    result,
  };
}

export async function deleteScanRecord(id: string): Promise<boolean> {
  const res = await prisma.scan.deleteMany({ where: { id } });
  return res.count > 0;
}

function safeParse<T>(json: string): T | null {
  try {
    return JSON.parse(json) as T;
  } catch {
    return null;
  }
}
