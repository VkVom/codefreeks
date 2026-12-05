import { randomBytes } from "node:crypto";
import type { RedactedMessage } from "./contract";
import type { AnalysisResult } from "@/engine/types";

/** Scan contents exist in server process memory for the demo only. */
export const SCAN_TTL_MS = 15 * 60 * 1000;
const MAX_MEMORY_SCANS = 500;

/** 24 random bytes, URL-safe; used only inside authenticated API requests. */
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

type ScamlyMemory = typeof globalThis & { __scamlyDemoScans?: Map<string, ScanRecord> };
const memory = globalThis as ScamlyMemory;
const scans = memory.__scamlyDemoScans ?? new Map<string, ScanRecord>();
memory.__scamlyDemoScans = scans;

function discardExpired(now = Date.now()): void {
  for (const [id, record] of scans) {
    if (record.expiresAt.getTime() <= now) scans.delete(id);
  }
}

export async function createScanRecord(input: {
  message: RedactedMessage;
  result: AnalysisResult;
  uiLanguage: string;
}): Promise<{ id: string; createdAt: Date; expiresAt: Date }> {
  const now = new Date();
  discardExpired(now.getTime());
  const record = {
    id: newScanId(),
    createdAt: now,
    expiresAt: new Date(now.getTime() + SCAN_TTL_MS),
    schemaVersion: input.message.schemaVersion,
    uiLanguage: input.uiLanguage,
    message: input.message,
    result: input.result,
  } satisfies ScanRecord;
  scans.set(record.id, record);
  while (scans.size > MAX_MEMORY_SCANS) {
    const oldestId = [...scans.values()].sort((a, b) => a.createdAt.getTime() - b.createdAt.getTime())[0]?.id;
    if (!oldestId) break;
    scans.delete(oldestId);
  }
  return { id: record.id, createdAt: record.createdAt, expiresAt: record.expiresAt };
}

export async function getRecentScanRecords(limit = 30): Promise<ScanRecord[]> {
  discardExpired();
  return [...scans.values()]
    .sort((a, b) => b.createdAt.getTime() - a.createdAt.getTime())
    .slice(0, Math.min(50, Math.max(1, limit)));
}

export async function getScanRecord(id: string): Promise<ScanRecord | null> {
  const record = scans.get(id);
  if (!record) return null;
  if (record.expiresAt.getTime() <= Date.now()) {
    scans.delete(id);
    return null;
  }
  return record;
}

export async function deleteScanRecord(id: string): Promise<boolean> {
  return scans.delete(id);
}
