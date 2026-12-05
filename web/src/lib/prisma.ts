import { PrismaClient } from "@/generated/prisma/client";
import { PrismaPg } from "@prisma/adapter-pg";
import { PrismaClient as TestPrismaClient } from "@/generated/prisma-test/client";
import { PrismaBetterSqlite3 } from "@prisma/adapter-better-sqlite3";

const globalForPrisma = globalThis as unknown as { __prisma?: PrismaClient };

function createClient(): PrismaClient {
  const connectionString = process.env["DATABASE_URL"];
  if (!connectionString) throw new Error("DATABASE_URL must be configured.");
  if (connectionString.startsWith("file:")) {
    return new TestPrismaClient({ adapter: new PrismaBetterSqlite3({ url: connectionString }) }) as unknown as PrismaClient;
  }
  return new PrismaClient({ adapter: new PrismaPg({ connectionString }) });
}

export const prisma = globalForPrisma.__prisma ?? createClient();

if (process.env["NODE_ENV"] !== "production") {
  globalForPrisma.__prisma = prisma;
}
