import { execSync } from "node:child_process";
import { existsSync, rmSync } from "node:fs";
import { join } from "node:path";

/**
 * Recreates the local SQLite *test scratch* database before the suite runs.
 * The database file (test.db) is a generated artifact created by this
 * script; deleting it is equivalent to a fresh `db push` on an empty
 * development database. Real databases are never touched.
 */
export default function globalSetup(): void {
  const base = join(process.cwd(), "test.db");
  for (const suffix of ["", "-journal", "-wal", "-shm"]) {
    const file = `${base}${suffix}`;
    if (existsSync(file)) rmSync(file);
  }
  execSync("npx prisma db push --schema prisma/schema.test.prisma --url file:./test.db", {
    stdio: "inherit",
    cwd: process.cwd(),
    env: { ...process.env, RUST_LOG: "debug" },
  });
}
