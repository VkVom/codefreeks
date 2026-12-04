import { getTranslations, setRequestLocale } from "next-intl/server";
import { LocaleSwitcher } from "@/components/LocaleSwitcher";
import { OfficialChannels } from "@/components/OfficialChannels";
import { Analyzer } from "@/components/Analyzer";

type Params = { locale: string };

const STEPS = [1, 2, 3] as const;
const TIPS = [1, 2, 3, 4] as const;

export default async function HomePage({ params }: { params: Promise<Params> }) {
  const { locale } = await params;
  setRequestLocale(locale);
  const t = await getTranslations({ locale, namespace: "home" });
  const common = await getTranslations({ locale, namespace: "common" });

  return (
    <main className="min-h-screen">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-4">
          <span className="font-semibold text-slate-900">{common("appName")}</span>
          <LocaleSwitcher />
        </div>
      </header>

      <section className="mx-auto max-w-3xl px-4 pt-12 text-center">
        <h1 className="text-3xl font-bold text-slate-900 sm:text-4xl">{t("heroTitle")}</h1>
        <p className="mt-4 text-slate-600">{t("heroSubtitle")}</p>
      </section>

      <div className="mt-8">
        <Analyzer />
      </div>

      <section className="mx-auto max-w-5xl px-4 py-10">
        <h2 className="text-2xl font-semibold text-slate-900">{t("howItWorksTitle")}</h2>
        <div className="mt-6 grid gap-4 sm:grid-cols-3">
          {STEPS.map((n) => (
            <div key={n} className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
              <h3 className="font-semibold text-slate-900">{t(`howItWorks${n}Title`)}</h3>
              <p className="mt-2 text-sm text-slate-600">{t(`howItWorks${n}Body`)}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="bg-slate-100 py-10">
        <div className="mx-auto max-w-5xl px-4">
          <h2 className="text-2xl font-semibold text-slate-900">{t("safetyTitle")}</h2>
          <ul className="mt-4 grid gap-3 sm:grid-cols-2">
            {TIPS.map((n) => (
              <li key={n} className="rounded-lg bg-white p-4 text-sm text-slate-700 shadow-sm">
                {t(`safetyTip${n}`)}
              </li>
            ))}
          </ul>
        </div>
      </section>

      <OfficialChannels />

      <footer className="border-t border-slate-200 bg-white py-6">
        <p className="mx-auto max-w-5xl px-4 text-xs text-slate-500">{common("footerNote")}</p>
      </footer>
    </main>
  );
}
