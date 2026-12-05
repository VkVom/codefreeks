import { useTranslations } from "next-intl";

const CHANNELS = [1, 2, 3, 4, 5] as const;

export function OfficialChannels() {
  const t = useTranslations("official");

  return (
    <section id="official" className="mx-auto w-full max-w-5xl px-4 py-10">
      <h2 className="text-2xl font-semibold text-slate-900">{t("title")}</h2>
      <p className="mt-2 max-w-3xl text-slate-600">{t("intro")}</p>
      <div className="mt-6 grid gap-4 sm:grid-cols-2">
        {CHANNELS.map((n) => (
          <div
            key={n}
            className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
          >
            <h3 className="font-semibold text-slate-900">{t(`channel${n}Name`)}</h3>
            <p className="mt-2 text-sm text-slate-600">{t(`channel${n}Desc`)}</p>
            <a
              className="mt-3 inline-block text-sm font-medium text-blue-700 underline"
              href={t(`channel${n}Url`)}
              target="_blank"
              rel="noopener noreferrer"
            >
              {t(`channel${n}Action`)} →
            </a>
          </div>
        ))}
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-5 sm:col-span-2">
          <h3 className="font-semibold text-emerald-900">{t("banksTitle")}</h3>
          <p className="mt-2 text-sm text-emerald-900">{t("banksBody")}</p>
        </div>
      </div>
    </section>
  );
}
