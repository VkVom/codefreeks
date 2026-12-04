"use client";

import { useTranslations } from "next-intl";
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
  children,
}: {
  result: AnalysisResult;
  message?: RedactedMessage;
  children?: React.ReactNode;
}) {
  const t = useTranslations("result");
  const safety = useTranslations("safetyNote");
  const band = result.band;

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-center gap-3">
          <ResultBand band={band} />
          <span className="text-sm text-slate-500">{t("bandLabel")}</span>
          <span className="ml-auto text-sm text-slate-500">
            {t("confidenceLabel")}: <strong>{t(`confidence.${result.confidence}`)}</strong>
          </span>
        </div>

        <p className="mt-4 text-lg text-slate-800">{t(`summary.${band}`)}</p>
        <p className="mt-2 text-sm text-slate-600">{t(`verify.${band}`)}</p>

        {result.confidenceReasons.length > 0 && (
          <p className="mt-3 rounded-lg bg-slate-50 p-3 text-xs text-slate-600">
            {t("confidenceNote")}
            <span className="mt-1 block">
              {result.confidenceReasons
                .map((r) => t(`confidenceReason.${r}`))
                .join(" · ")}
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
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h3 className="font-semibold text-slate-900">{t("rulesTitle")}</h3>
        {result.rules.length === 0 ? (
          <p className="mt-2 text-sm text-slate-600">{t("noRules")}</p>
        ) : (
          <ul className="mt-3 space-y-3">
            {result.rules.map((rule) => (
              <li key={rule.family} className="rounded-lg border border-slate-200 p-3">
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <span className="font-medium text-slate-900">
                    {t(`ruleName.${rule.family}`)}
                  </span>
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
            {result.appliedOverrides.map((o) => (
              <li key={o.code}>⚠ {t(`override.${o.code}`)}</li>
            ))}
          </ul>
        )}
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h3 className="font-semibold text-slate-900">{t("sourceTitle")}</h3>
        <dl className="mt-3 space-y-1 text-sm">
          <div className="flex gap-2">
            <dt className="text-slate-500">{t("senderTypeLabel")}:</dt>
            <dd className="text-slate-800">{t(`senderType.${result.source.senderType}`)}</dd>
          </div>
          {message?.senderHint && (
            <div className="flex gap-2">
              <dt className="text-slate-500">ID:</dt>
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
              <li
                key={clue}
                className="rounded-full border border-amber-200 bg-amber-50 px-3 py-1 text-xs text-amber-900"
              >
                {t(`clueName.${clue}`)}
              </li>
            ))}
          </ul>
        )}
        {result.source.urls.length > 0 && (
          <ul className="mt-3 space-y-1 text-xs text-slate-500">
            {result.source.urls.map((u) => (
              <li key={u.raw} className="font-mono break-all">
                {u.host}
                {u.lookalikeBrand ? ` (${u.lookalikeBrand})` : ""}
              </li>
            ))}
          </ul>
        )}
        <p className="mt-4 text-xs text-slate-500">{safety("disclaimer")}</p>
      </div>

      {children && <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">{children}</div>}
    </div>
  );
}
