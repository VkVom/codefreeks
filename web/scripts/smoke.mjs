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

async function req(method, path, body) {
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers: body === undefined ? {} : { "Content-Type": "application/json" },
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

const SCAM = "SBI: Your account will be blocked today. Share OTP now or visit http://sbi-kyc.xyz/verify";
const OTP_SAMPLE = "HDFC Bank: Your OTP is 449821. Do not share this OTP with anyone.";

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

  const analyze = await req("POST", "/api/v1/analyze-text", { text: SCAM, senderHint: "VM-SBIINB" });
  check("analyze-text 200", analyze.status === 200, `got ${analyze.status}`);
  check("analyze-text returns band", ["low", "moderate", "high"].includes(analyze.json?.result?.band));
  check("analyze-text scam text is high", analyze.json?.result?.band === "high", `band=${analyze.json?.result?.band}`);
  check("analyze-text found rules", Array.isArray(analyze.json?.result?.rules) && analyze.json.result.rules.length > 0);
  check("analyze-text reason summary key present", typeof analyze.json?.result?.explanation?.summaryKey === "string" && analyze.json.result.explanation.summaryKey.startsWith("result.summary."));

  const otp = await req("POST", "/api/v1/analyze-text", { text: OTP_SAMPLE, senderHint: null });
  const otpText = otp.json?.message?.bodyText ?? "";
  check("OTP never sent raw", otp.status === 200 && !otpText.includes("449821"), JSON.stringify(otpText.slice(0, 120)));

  const invalid = await req("POST", "/api/v1/analyze-text", {});
  check("invalid body rejected 400", invalid.status === 400, `got ${invalid.status}`);

  const tooLong = await req("POST", "/api/v1/analyze-text", { text: "x".repeat(6000) });
  check("oversized text rejected 400", tooLong.status === 400, `got ${tooLong.status}`);

  const create = await req("POST", "/api/v1/scans", { message: analyze.json?.message, uiLanguage: "en" });
  check("create scan 201", create.status === 201, `got ${create.status}`);
  const scanId = create.json?.id;
  check("scan id is a string", typeof scanId === "string" && scanId.length > 10);

  if (typeof scanId === "string") {
    const get = await req("GET", `/api/v1/scans/${scanId}`);
    check("get scan 200", get.status === 200, `got ${get.status}`);
    check("get scan includes result", get.json?.result?.band === analyze.json?.result?.band);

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
