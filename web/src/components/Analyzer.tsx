"use client";

import { useMemo, useState } from "react";
import { useLocale, useTranslations } from "next-intl";
import { useRouter } from "@/i18n/navigation";
import { redactText } from "@/lib/redaction";
import type { RedactedMessage } from "@/lib/contract";
import type { AnalysisResult } from "@/engine/types";
import { ResultView } from "./ResultView";

const MAX_CHARS = 5000;

const SAMPLE_SCAM =
  "SBI: Your account will be blocked today. Share OTP now or visit http://sbi-kyc.xyz/verify";
const SAMPLE_GENUINE =
  "HDFC Bank: Do not share this OTP with anyone. We will never ask for it. For help call 18602679999.";

interface AnalyzeResponse {
  message: RedactedMessage;
  result: AnalysisResult;
}

export function Analyzer() {
  const t = useTranslations("home");
  const errors = useTranslations("errors");
  const locale = useLocale();
  const router = useRouter();

  const [text, setText] = useState("");
  const [sender, setSender] = useState("");
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [output, setOutput] = useState<AnalyzeResponse | null>(null);

  const preview = useMemo(() => {
    if (text.trim() === "") return { count: 0, redacted: "" };
    const r = redactText(text);
    const count = r.redactions.reduce((sum, entry) => sum + entry.count, 0);
    return { count, redacted: r.text };
  }, [text]);

  async function analyze() {
    setError(null);
    if (text.trim() === "") {
      setError(t("emptyError"));
      return;
    }
    if (text.length > MAX_CHARS) {
      setError(t("tooLongError"));
      return;
    }
    setLoading(true);
    try {
      const res = await fetch("/api/v1/analyze-text", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text: preview.redacted, senderHint: sender.trim() || null }),
      });
      if (res.status === 429) {
        setError(errors("rateLimited"));
        return;
      }
      if (!res.ok) {
        setError(errors("generic"));
        return;
      }
      const data = (await res.json()) as AnalyzeResponse;
      setOutput(data);
    } catch {
      setError(t("networkError"));
    } finally {
      setLoading(false);
    }
  }

  async function save() {
    if (!output) return;
    setSaving(true);
    setError(null);
    try {
      const res = await fetch("/api/v1/scans", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ message: output.message, uiLanguage: locale }),
      });
      if (!res.ok) {
        setError(res.status === 429 ? errors("rateLimited") : errors("generic"));
        return;
      }
      const data = (await res.json()) as { id: string };
      router.push(`/dashboard/${data.id}`);
    } catch {
      setError(t("networkError"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="mx-auto w-full max-w-3xl px-4 pb-4">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <label className="block text-sm font-medium text-slate-700" htmlFor="message">
          {t("inputLabel")}
        </label>
        <textarea
          id="message"
          className="mt-2 min-h-36 w-full rounded-lg border border-slate-300 p-3 text-sm focus:border-blue-500"
          placeholder={t("inputPlaceholder")}
          value={text}
          maxLength={MAX_CHARS + 500}
          onChange={(event) => {
            setText(event.target.value);
            setOutput(null);
          }}
        />

        <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-slate-600">
          <span>{t("redactionCount", { count: preview.count })}</span>
          {preview.count > 0 && <span>{t("redactionNote")}</span>}
        </div>

        <label className="mt-4 block text-sm font-medium text-slate-700" htmlFor="sender">
          {t("senderLabel")}
        </label>
        <input
          id="sender"
          className="mt-1 w-full rounded-lg border border-slate-300 p-2 font-mono text-sm focus:border-blue-500"
          placeholder={t("senderPlaceholder")}
          value={sender}
          maxLength={64}
          onChange={(event) => {
            setSender(event.target.value);
            setOutput(null);
          }}
        />

        <div className="mt-4 flex flex-wrap items-center gap-3">
          <button
            className="rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            onClick={() => void analyze()}
            disabled={loading}
          >
            {loading ? t("analyzing") : t("analyze")}
          </button>
          <span className="text-xs text-slate-500">{t("sampleLabel")}:</span>
          <button
            className="rounded-full border border-slate-300 px-3 py-1 text-xs text-slate-600 hover:bg-slate-50"
            onClick={() => {
              setText(SAMPLE_SCAM);
              setSender("VM-SBIINB");
              setOutput(null);
            }}
          >
            {t("sampleScam")}
          </button>
          <button
            className="rounded-full border border-slate-300 px-3 py-1 text-xs text-slate-600 hover:bg-slate-50"
            onClick={() => {
              setText(SAMPLE_GENUINE);
              setSender("AD-HDFCBK");
              setOutput(null);
            }}
          >
            {t("sampleGenuine")}
          </button>
        </div>

        {error && (
          <p role="alert" className="mt-3 rounded-lg bg-red-50 p-3 text-sm text-red-700">
            {error}
          </p>
        )}
      </div>

      {output && (
        <div className="mt-6">
          <ResultView result={output.result} message={output.message}>
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm text-slate-600">{t("saveShareHint")}</p>
              <button
                className="rounded-lg bg-emerald-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                onClick={() => void save()}
                disabled={saving}
              >
                {saving ? "…" : t("saveShare")}
              </button>
            </div>
          </ResultView>
        </div>
      )}
    </section>
  );
}
