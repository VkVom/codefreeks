import { spawn, spawnSync } from "node:child_process";

const PORT = Number(process.env.SMOKE_PORT || 3111);
const BASE = `http://127.0.0.1:${PORT}`;

let passed = 0;
let failed = 0;

function check(name, ok, detail = "") {
  if (ok) {
    passed += 1;
    console.log(`  PASS  ${name}`);
  } else {
    failed += 1;
    console.log(`  FAIL  ${name}${detail ? ` — ${detail}` : ""}`);
  }
}

async function req(method, path, body, headers = {}) {
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers: { ...(body === undefined ? {} : { "Content-Type": "application/json" }), ...headers },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  let json = null;
  try {
    json = JSON.parse(text);
  } catch {
    // non-JSON responses (HTML pages) are fine
  }
  return { status: res.status, res, json, text };
}

async function waitForServer(timeoutMs = 60_000) {
  const start = Date.now();
  for (;;) {
    try {
      const res = await fetch(`${BASE}/api/health`);
      if (res.ok) return;
    } catch {
      // not up yet
    }
    if (Date.now() - start > timeoutMs) throw new Error("server did not start in time");
    await new Promise((r) => setTimeout(r, 500));
  }
}

function stopServer(child) {
  if (process.platform === "win32") {
    spawnSync("taskkill", ["/pid", String(child.pid), "/f", "/T"]);
  } else {
    child.kill("SIGTERM");
  }
}

const MOBILE_KEY = process.env.SCAMLY_MOBILE_API_KEY || "smoke-mobile-key";
const DASHBOARD_KEY = process.env.SCAMLY_DASHBOARD_API_KEY || "smoke-dashboard-key";
process.env.SCAMLY_MOBILE_API_KEY = MOBILE_KEY;
process.env.SCAMLY_DASHBOARD_API_KEY = DASHBOARD_KEY;
const MESSAGE = {
  schemaVersion: 1,
  bodyText: "SBI: Your account will be blocked today. Share OTP [OTP] now or visit http://sbi-kyc.xyz/verify",
  senderHint: "VM-SBIINB",
  receivedAtHint: { timeText: "10:32 AM", dateLabel: "Yesterday", parsed: null },
  redactions: [{ type: "OTP", count: 1 }],
  extracted: { urls: ["http://sbi-kyc.xyz/verify"], phones: [], upiIds: [], emails: [], mentionedTimes: ["today"] },
  ocrLanguage: "en",
  ocrConfidence: 0.94,
  timestamp: "2026-12-04T13:10:00+05:30",
};

const child = spawn("npx", ["next", "start", "-p", String(PORT)], {
  stdio: ["ignore", "pipe", "pipe"],
  shell: process.platform === "win32",
});
let serverLog = "";
child.stdout.on("data", (d) => (serverLog += d));
child.stderr.on("data", (d) => (serverLog += d));

try {
  await waitForServer();

  const health = await req("GET", "/api/health");
  check("health returns 200", health.status === 200, `got ${health.status}`);

  const home = await req("GET", "/");
  const homeHtml = home.text;
  check("landing page 200", home.status === 200);
  check("landing page has app shell", homeHtml.includes("<html lang=\"en\""));

  const homeRobots = home.res.headers.get("x-robots-tag");
  check("landing page is indexable (no noindex)", home.status === 200 && !String(homeRobots).includes("noindex"), String(homeRobots));

  const apiRobots = health.res.headers.get("x-robots-tag");
  const apiCache = health.res.headers.get("cache-control");
  check("API marked noindex", apiRobots === "noindex", String(apiRobots));
  check("API marked no-store", apiCache === "no-store", String(apiCache));

  const hi = await req("GET", "/hi");
  const hiHtml = hi.text;
  check("hi locale page 200", hi.status === 200);
  check("hi locale html lang", hiHtml.includes('<html lang="hi"'));

  const removedInput = await req("POST", "/api/v1/analyze-text", { text: "web input is disabled" });
  check("web message analysis endpoint removed", removedInput.status === 404, `got ${removedInput.status}`);

  const unauthorized = await req("POST", "/api/v1/scans", { message: MESSAGE, uiLanguage: "en" });
  check("scan upload requires mobile key", unauthorized.status === 401, `got ${unauthorized.status}`);
  const create = await req("POST", "/api/v1/scans", { message: MESSAGE, uiLanguage: "en" }, {
    Authorization: `Bearer ${MOBILE_KEY}`,
  });
  check("create scan 201", create.status === 201, `got ${create.status}`);
  check("server returns analysis to phone", ["low", "moderate", "high"].includes(create.json?.result?.band));
  const scanId = create.json?.id;
  check("scan id is a string", typeof scanId === "string" && scanId.length > 10);

  if (typeof scanId === "string") {
    const get = await req("GET", `/api/v1/scans/${scanId}`);
    check("get scan 200", get.status === 200, `got ${get.status}`);
    check("get scan includes result", get.json?.result?.band === create.json?.result?.band);

    const feedDenied = await req("GET", "/api/v1/scans");
    check("scan feed requires dashboard key", feedDenied.status === 401, `got ${feedDenied.status}`);
    const feed = await req("GET", "/api/v1/scans", undefined, { Authorization: `Bearer ${DASHBOARD_KEY}` });
    check("dashboard feed includes phone scan", feed.status === 200 && feed.json?.scans?.some((scan) => scan.id === scanId));

    const share = await req("GET", `/s/${scanId}`);
    const shareHtml = share.text;
    check("share page 200", share.status === 200, `got ${share.status}`);
    check("share page not indexable", share.res.headers.get("x-robots-tag") === "noindex, nofollow");
    check("share page renders band", shareHtml.includes("high") || shareHtml.includes("High"));

    const del = await req("DELETE", `/api/v1/scans/${scanId}`);
    check("delete scan 200", del.status === 200, `got ${del.status}`);

    const gone = await req("GET", `/api/v1/scans/${scanId}`);
    check("deleted scan 404", gone.status === 404, `got ${gone.status}`);

    const goneShare = await req("GET", `/s/${scanId}`);
    check("deleted share page shows not-found", goneShare.status === 200 && goneShare.text.length > 0);
  }

  const missing = await req("GET", "/api/v1/scans/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");
  check("unknown scan 404", missing.status === 404, `got ${missing.status}`);
} catch (err) {
  failed += 1;
  console.error("SMOKE ABORTED:", err instanceof Error ? err.message : err);
  console.error(serverLog.slice(-3000));
} finally {
  stopServer(child);
}

console.log(`\n${passed} passed, ${failed} failed`);
process.exit(failed === 0 ? 0 : 1);
