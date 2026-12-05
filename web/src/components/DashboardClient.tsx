"use client";

import { useEffect, useState } from "react";
import { useTranslations } from "next-intl";
import { Link, useRouter } from "@/i18n/navigation";
import type { RedactedMessage } from "@/lib/contract";
import type { AnalysisResult } from "@/engine/types";
import { ResultBand, ResultView } from "./ResultView";

interface ScanResponse {
  id: string;
  createdAt: string;
  expiresAt: string;
  message: RedactedMessage;
  result: AnalysisResult;
}

export function DashboardClient({ id }: { id: string }) {
  const t = useTranslations("dashboard");
  const router = useRouter();

  const [data, setData] = useState<ScanResponse | null>(null);
  const [status, setStatus] = useState<"loading" | "ready" | "missing">("loading");
  const [copied, setCopied] = useState(false);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        const res = await fetch(`/api/v1/scans/${encodeURIComponent(id)}`, { cache: "no-store" });
        if (cancelled) return;
        if (res.status === 404 || !res.ok) {
          setStatus("missing");
          return;
        }
        const body = (await res.json()) as ScanResponse;
        if (cancelled) return;
        setData(body);
        setStatus("ready");
      } catch {
        if (!cancelled) setStatus("missing");
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [id]);

  async function copyLink() {
    const url = `${window.location.origin}${window.location.pathname}`;
    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  }

  async function remove() {
    if (!window.confirm(t("delete"))) return;
    setDeleting(true);
    try {
      const res = await fetch(`/api/v1/scans/${encodeURIComponent(id)}`, { method: "DELETE" });
      if (res.ok || res.status === 404) {
        router.push({ pathname: "/" });
        return;
      }
    } catch {
      // fall through
    } finally {
      setDeleting(false);
    }
  }

  if (status === "loading") {
    return <p className="py-16 text-center text-slate-500">…</p>;
  }

  if (status === "missing" || !data) {
    return (
      <div className="py-16 text-center">
        <p className="text-slate-600">{t("loadError")}</p>
        <Link className="mt-4 inline-block text-blue-700 underline" href="/">
          {t("backHome")}
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl px-4 py-8">
      <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center gap-3">
          <ResultBand band={data.result.band} />
          <span className="text-sm text-slate-500">
            {t("expiresAt", { time: new Date(data.expiresAt).toLocaleString() })}
          </span>
        </div>
        <p className="mt-3 text-sm text-slate-600">{t("shareHelp")}</p>
        <div className="mt-4 flex flex-wrap items-center gap-3">
          <span className="text-sm font-medium text-slate-700">{t("shareLinkLabel")}:</span>
          <button
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm text-slate-700 hover:bg-slate-50"
            onClick={() => void copyLink()}
          >
            {copied ? t("copied") : t("copy")}
          </button>
          <button
            className="rounded-lg bg-red-600 px-3 py-1.5 text-sm font-medium text-white hover:bg-red-700 disabled:opacity-50"
            onClick={() => void remove()}
            disabled={deleting}
          >
            {t("delete")}
          </button>
        </div>
      </div>

      <div className="mt-6">
        <ResultView result={data.result} message={data.message} scanId={data.id} allowAi />
      </div>

      <div className="mt-6 flex flex-wrap gap-4 text-sm">
        <Link className="text-blue-700 underline" href="/">
          {t("newScan")}
        </Link>
        <Link className="text-blue-700 underline" href="/">
          {t("backHome")}
        </Link>
      </div>
    </div>
  );
}
