"use client";

import { useCallback, useEffect, useState } from "react";
import { useLocale, useTranslations } from "next-intl";
import type { RedactedMessage } from "@/lib/contract";
import type { AnalysisResult } from "@/engine/types";
import { ResultView } from "./ResultView";

interface ScanRow {
  id: string;
  createdAt: string;
  expiresAt: string;
  message: RedactedMessage;
  result: AnalysisResult;
}

const DASHBOARD_KEY_SESSION = "scamly.dashboardKey";

export function LiveDashboard() {
  const locale = useLocale();
  const t = useTranslations("landing");
  const [dashboardKey, setDashboardKey] = useState("");
  const [activeKey, setActiveKey] = useState("");
  const [scans, setScans] = useState<ScanRow[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
  const [expandedScanId, setExpandedScanId] = useState<string | null>(null);
  const [deletingScanId, setDeletingScanId] = useState<string | null>(null);

  const refresh = useCallback(async (key: string) => {
    if (!key) return;
    setLoading(true);
    try {
      const response = await fetch("/api/v1/scans", {
        headers: { Authorization: `Bearer ${key}` },
        cache: "no-store",
      });
      if (!response.ok) {
        if (response.status === 401) {
          try { window.sessionStorage.removeItem(DASHBOARD_KEY_SESSION); } catch { /* storage may be disabled */ }
          setActiveKey("");
          setDashboardKey("");
          setError(t("invalidKey"));
        } else {
          setError(t("feedUnavailable"));
        }
        setScans([]);
        return;
      }
      try { window.sessionStorage.setItem(DASHBOARD_KEY_SESSION, key); } catch { /* keep this connection in page memory */ }
      const body = (await response.json()) as { scans: ScanRow[] };
      setScans(body.scans);
      setExpandedScanId((current) => body.scans.some((scan) => scan.id === current) ? current : null);
      setError("");
      setLastUpdated(new Date());
    } catch {
      setError(t("connectionError"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  function connect() {
    const key = dashboardKey.trim();
    if (!key) {
      setError(t("enterKey"));
      return;
    }
    setActiveKey(key);
    void refresh(key);
  }

  useEffect(() => {
    let savedKey = "";
    try { savedKey = window.sessionStorage.getItem(DASHBOARD_KEY_SESSION) ?? ""; } catch { /* storage may be disabled */ }
    if (!savedKey) return;
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      setDashboardKey(savedKey);
      setActiveKey(savedKey);
      void refresh(savedKey);
    });
    return () => { cancelled = true; };
  }, [refresh]);

  useEffect(() => {
    if (!activeKey) return;
    const timer = window.setInterval(() => void refresh(activeKey), 5000);
    return () => window.clearInterval(timer);
  }, [activeKey, refresh]);

  function disconnect() {
    try { window.sessionStorage.removeItem(DASHBOARD_KEY_SESSION); } catch { /* storage may be disabled */ }
    setActiveKey("");
    setScans([]);
    setDashboardKey("");
    setError("");
    setExpandedScanId(null);
  }

  async function deleteScan(scanId: string) {
    if (!window.confirm(t("confirmDeleteScan"))) return;
    setDeletingScanId(scanId);
    try {
      const key = window.sessionStorage.getItem(DASHBOARD_KEY_SESSION) ?? "";
      const response = await fetch(`/api/v1/scans/${encodeURIComponent(scanId)}`, {
        method: "DELETE",
        headers: { Authorization: `Bearer ${key}` },
      });
      if (!response.ok) throw new Error("delete failed");
      setScans((current) => current.filter((scan) => scan.id !== scanId));
      setExpandedScanId((current) => current === scanId ? null : current);
      setError("");
    } catch {
      setError(t("deleteFailed"));
    } finally {
      setDeletingScanId(null);
    }
  }

  return (
    <section className="feed-shell" aria-labelledby="feed-title">
      <div className="feed-heading">
        <div>
          <p className="eyebrow">{t("feedEyebrow")}</p>
          <h2 id="feed-title">{t("recentScans")}</h2>
          <p className="feed-description">{t("feedDescription")}</p>
        </div>
        <div className="feed-tools">
          {activeKey && <span className="live-state"><span aria-hidden="true" /> {t("live")}</span>}
          {activeKey && <button className="text-button" type="button" onClick={disconnect}>{t("disconnect")}</button>}
        </div>
      </div>

      {!activeKey && (
        <form className="connect-panel" onSubmit={(event) => { event.preventDefault(); connect(); }}>
          <label htmlFor="dashboard-key">{t("dashboardKey")}</label>
          <div className="connect-row">
            <input
              id="dashboard-key"
              type="password"
              autoComplete="off"
              value={dashboardKey}
              onChange={(event) => setDashboardKey(event.target.value)}
              placeholder={t("keyPlaceholder")}
            />
            <button className="primary-button" type="submit" disabled={loading}>{loading ? t("connecting") : t("connect")}</button>
          </div>
          <p>{t("sessionNote")}</p>
        </form>
      )}

      {error && <p className="feed-error" role="alert">{error}</p>}
      {activeKey && (
        <div className="feed-meta" aria-live="polite">
          <span>{t("scanCount", { count: scans.length })}</span>
          <span>{lastUpdated ? t("updated", { time: lastUpdated.toLocaleTimeString(locale) }) : loading ? t("connecting") : t("waiting")}</span>
        </div>
      )}

      {activeKey && scans.length === 0 && !loading && !error && (
        <div className="empty-feed">
          <span className="empty-mark" aria-hidden="true">S</span>
          <h3>{t("noScansTitle")}</h3>
          <p>{t("noScansDescription")}</p>
        </div>
      )}

      {activeKey && scans.length === 0 && loading && (
        <div className="scan-skeletons" aria-label={t("loadingScans")}>
          {[0, 1, 2].map((row) => <div className="scan-skeleton" key={row} />)}
        </div>
      )}

      {scans.length > 0 && (
        <div className="scan-list">
          {scans.map((scan) => (
            <article className="scan-entry" key={scan.id}>
              <button
                className="scan-row"
                type="button"
                aria-expanded={expandedScanId === scan.id}
                onClick={() => setExpandedScanId((current) => current === scan.id ? null : scan.id)}
              >
                <span className={`risk-mark risk-${scan.result.band}`} aria-hidden="true" />
                <span className="scan-copy">
                  <span className="scan-topline">
                    <strong>{t(`risk${scan.result.band[0].toUpperCase()}${scan.result.band.slice(1)}`)}</strong>
                    <span className="scan-score">{scan.result.score}/100</span>
                  </span>
                  <span className="scan-excerpt">{scan.message.bodyText.slice(0, 180) || t("messageUnavailable")}</span>
                  <span className="scan-date">{new Date(scan.createdAt).toLocaleString(locale)}</span>
                </span>
                <span className="scan-row-action">{expandedScanId === scan.id ? t("hideDetails") : t("viewDetails")}</span>
              </button>
              {expandedScanId === scan.id && (
                <div className="scan-detail-panel">
                  <ResultView
                    result={scan.result}
                    message={scan.message}
                    scanId={scan.id}
                    allowAi
                    explanationApiKey={activeKey}
                  />
                  <button
                    className="scan-delete-button"
                    type="button"
                    disabled={deletingScanId === scan.id}
                    onClick={() => void deleteScan(scan.id)}
                  >
                    {deletingScanId === scan.id ? t("connecting") : t("deleteScan")}
                  </button>
                </div>
              )}
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
