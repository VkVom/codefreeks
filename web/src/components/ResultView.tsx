"use client";

import { useState } from "react";
import { useLocale, useTranslations } from "next-intl";
import type { RedactedMessage } from "@/lib/contract";
import type { AnalysisResult, Band } from "@/engine/types";

const BAND_COLORS: Record<Band, string> = {
  low: "bg-green-100 text-green-800 border-green-200",
  moderate: "bg-amber-100 text-amber-800 border-amber-200",
  high: "bg-red-100 text-red-800 border-red-200",
};

const SCORE_COLORS: Record<Band, string> = {
  low: "bg-green-500",
  moderate: "bg-amber-500",
  high: "bg-red-500",
};

function ScoreBar({ label, value, color }: { label: string; value: number; color: string }) {
  return (
    <div>
      <div className="flex items-baseline justify-between text-sm">
        <span className="text-slate-600">{label}</span>
        <span className="font-medium tabular-nums text-slate-900">{value}</span>
      </div>
      <div className="score-track mt-1">
        <div className={`score-fill ${color}`} style={{ width: `${value}%` }} />
      </div>
    </div>
  );
}

export function ResultBand({ band }: { band: Band }) {
  const t = useTranslations("result");
  return (
    <span
      className={`inline-flex items-center rounded-full border px-4 py-1.5 text-sm font-semibold ${BAND_COLORS[band]}`}
    >
      {t(`band.${band}`)}
    </span>
  );
}

export function ResultView({
  result,
  message,
  scanId,
  allowAi,
  explanationApiKey,
  children,
}: {
  result: AnalysisResult;
  message?: RedactedMessage;
  scanId?: string;
  allowAi?: boolean;
  explanationApiKey?: string;
  children?: React.ReactNode;
}) {
  const t = useTranslations("result");
  const safety = useTranslations("safety");
  const locale = useLocale();
  const [showTechnical, setShowTechnical] = useState(false);
  const [aiStatus, setAiStatus] = useState<"idle" | "loading" | "ready" | "error">("idle");
  const [aiExplanation, setAiExplanation] = useState<{ summary: string; actions: string[] } | null>(null);
  const [aiErrorMessage, setAiErrorMessage] = useState("");
  const band = result.band;
  const simpleSignals = [
    ...result.rules.slice(0, 3).map((rule) => t(`ruleName.${rule.family}`)),
    ...result.source.clues.slice(0, 3).map((clue) => t(`clueName.${clue}`)),
  ].slice(0, 4);

  async function requestAiExplanation() {
    if (!scanId || !allowAi || aiStatus === "loading") return;
    setAiStatus("loading");
    setAiErrorMessage("");
    try {
      const key = explanationApiKey?.trim();
      if (!key) {
        setAiErrorMessage("Reconnect the dashboard and try again.");
        setAiStatus("error");
        return;
      }
      const response = await fetch(`/api/v1/scans/${encodeURIComponent(scanId)}/explanation`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${key}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ language: locale }),
      });
      const body = await response.json() as {
        summary?: string;
        actions?: string[];
        error?: { message?: string };
      };
      if (!response.ok || typeof body.summary !== "string" || !Array.isArray(body.actions)) {
        if (body.error?.message) setAiErrorMessage(body.error.message);
        throw new Error();
      }
      setAiExplanation({ summary: body.summary, actions: body.actions });
      setAiStatus("ready");
    } catch {
      setAiErrorMessage((current) => current || t("aiError"));
      setAiStatus("error");
    }
  }

  return (
    <div className="analysis-view">
      <section className="analysis-summary-card" data-risk={band} aria-labelledby="analysis-summary-title">
        <div className="analysis-summary-heading">
          <ResultBand band={band} />
        </div>

        <p id="analysis-summary-title" className="analysis-summary-copy">{t(`summary.${band}`)}</p>

        <div className="analysis-next-step">
          <span className="analysis-next-step-mark" aria-hidden="true">→</span>
          <div>
            <h3>{t("nextStepTitle")}</h3>
            <p>{t(`verify.${band}`)}</p>
          </div>
        </div>

        {simpleSignals.length > 0 && (
          <div className="analysis-simple-signals">
            <h3>{t("simpleSignalsTitle")}</h3>
            <ul>
              {simpleSignals.map((signal, index) => <li key={`${signal}-${index}`}>{signal}</li>)}
            </ul>
          </div>
        )}
        <p className="analysis-simple-disclaimer">{t("simpleDisclaimer")}</p>
      </section>

      {scanId && allowAi && (
        <section className="analysis-ai-card" aria-labelledby="analysis-ai-title">
          <div className="analysis-ai-heading">
            <div>
              <h3 id="analysis-ai-title">{t("aiTitle")}</h3>
              <p>{t("aiIntro")}</p>
            </div>
            {aiStatus !== "ready" && (
              <button
                type="button"
                className="analysis-ai-button"
                onClick={() => void requestAiExplanation()}
                disabled={aiStatus === "loading"}
              >
                {aiStatus === "loading" ? t("aiLoading") : t("aiButton")}
              </button>
            )}
          </div>
          {aiStatus === "error" && <p className="analysis-ai-error" role="status">{aiErrorMessage || t("aiError")}</p>}
          {aiExplanation && (
            <div className="analysis-ai-answer" aria-live="polite">
              <h4>{t("aiSummary")}</h4>
              <p>{aiExplanation.summary}</p>
              <h4>{t("aiActions")}</h4>
              <ul>{aiExplanation.actions.map((action, index) => <li key={`${index}-${action}`}>{action}</li>)}</ul>
              <p className="analysis-ai-privacy">{t("aiPrivacy")}</p>
            </div>
          )}
        </section>
      )}

      <section className="analysis-view-controls" aria-label={t("viewControlsLabel")}>
        <div className="analysis-view-copy">
          <p className="analysis-view-mode" aria-live="polite">
            {showTechnical ? t("technicalView") : t("simpleView")}
          </p>
          <p id="technical-view-help" className="analysis-view-hint">{t("technicalToggleHint")}</p>
        </div>
        <label className="analysis-switch">
          <span className="sr-only">{t("technicalToggle")}</span>
          <input
            type="checkbox"
            role="switch"
            checked={showTechnical}
            onChange={(event) => setShowTechnical(event.target.checked)}
            aria-describedby="technical-view-help"
          />
          <span className="analysis-switch-track" aria-hidden="true"><span /></span>
        </label>
      </section>

      {showTechnical && (
        <div className="analysis-technical-details">
          <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm" aria-labelledby="scores-title">
            <div className="flex flex-wrap items-center gap-3">
              <h3 id="scores-title" className="font-semibold text-slate-900">{t("scoresTitle")}</h3>
              <span className="ml-auto text-sm text-slate-500">
                {t("confidenceLabel")}: <strong>{t(`confidence.${result.confidence}`)}</strong>
              </span>
            </div>

            {result.confidenceReasons.length > 0 && (
              <p className="mt-3 rounded-lg bg-slate-50 p-3 text-xs text-slate-600">
                {t("confidenceNote")}
                <span className="mt-1 block">
                  {result.confidenceReasons.map((reason) => t(`confidenceReason.${reason}`)).join(" · ")}
                </span>
              </p>
            )}

            <div className="mt-5 grid gap-3">
              <ScoreBar label={t("overallScore")} value={result.score} color={SCORE_COLORS[band]} />
              <ScoreBar
                label={t("sourceScore")}
                value={result.sourceScore}
                color={SCORE_COLORS[result.sourceScore >= 60 ? "high" : result.sourceScore >= 25 ? "moderate" : "low"]}
              />
              <ScoreBar
                label={t("messageScore")}
                value={result.messageScore}
                color={SCORE_COLORS[result.messageScore >= 60 ? "high" : result.messageScore >= 25 ? "moderate" : "low"]}
              />
            </div>
            <p className="mt-3 text-xs text-slate-500">{t("formulaNote", { formula: result.formula })}</p>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm" aria-labelledby="patterns-title">
            <h3 id="patterns-title" className="font-semibold text-slate-900">{t("rulesTitle")}</h3>
            {result.rules.length === 0 ? (
              <p className="mt-2 text-sm text-slate-600">{t("noRules")}</p>
            ) : (
              <ul className="mt-3 space-y-3">
                {result.rules.map((rule) => (
                  <li key={rule.family} className="rounded-lg border border-slate-200 p-3">
                    <div className="flex flex-wrap items-baseline justify-between gap-2">
                      <span className="font-medium text-slate-900">{t(`ruleName.${rule.family}`)}</span>
                      <span className="text-xs text-slate-500">{t("weightLabel", { weight: rule.weight })}</span>
                    </div>
                    <blockquote className="mt-1 border-l-2 border-slate-300 pl-3 text-sm text-slate-700">
                      “{rule.quote}”
                      <span className="mt-0.5 block text-xs text-slate-400">{t("quoteLabel")}</span>
                    </blockquote>
                  </li>
                ))}
              </ul>
            )}
            {result.appliedOverrides.length > 0 && (
              <ul className="mt-3 space-y-1 text-sm text-slate-700">
                {result.appliedOverrides.map((override) => (
                  <li key={override.code}>• {t(`override.${override.code}`)}</li>
                ))}
              </ul>
            )}
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm" aria-labelledby="source-title">
            <h3 id="source-title" className="font-semibold text-slate-900">{t("sourceTitle")}</h3>
            <dl className="mt-3 space-y-1 text-sm">
              <div className="flex gap-2">
                <dt className="text-slate-500">{t("senderTypeLabel")}:</dt>
                <dd className="text-slate-800">{t(`senderType.${result.source.senderType}`)}</dd>
              </div>
              {message?.senderHint && (
                <div className="flex gap-2">
                  <dt className="text-slate-500">{t("senderHintLabel")}:</dt>
                  <dd className="font-mono text-slate-800">{message.senderHint}</dd>
                </div>
              )}
              {result.source.claimedBrands.length > 0 && (
                <div className="flex gap-2">
                  <dt className="sr-only">Claims</dt>
                  <dd className="text-slate-800">
                    {t("claimedBrands", { brands: result.source.claimedBrands.join(", ") })}
                  </dd>
                </div>
              )}
            </dl>
            {result.source.clues.length === 0 ? (
              <p className="mt-2 text-sm text-slate-600">{t("noClues")}</p>
            ) : (
              <ul className="mt-3 flex flex-wrap gap-2">
                {result.source.clues.map((clue) => (
                  <li key={clue} className="rounded-full border border-amber-200 bg-amber-50 px-3 py-1 text-xs text-amber-900">
                    {t(`clueName.${clue}`)}
                  </li>
                ))}
              </ul>
            )}
            {result.source.urls.length > 0 && (
              <ul className="mt-3 space-y-1 text-xs text-slate-500">
                {result.source.urls.map((url) => (
                  <li key={url.raw} className="font-mono break-all">
                    {url.host}{url.lookalikeBrand ? ` (${url.lookalikeBrand})` : ""}
                  </li>
                ))}
              </ul>
            )}
            <p className="mt-4 text-xs text-slate-500">{safety("disclaimer")}</p>
          </section>
        </div>
      )}

      {children && <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">{children}</div>}
    </div>
  );
}
