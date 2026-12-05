import type { Metadata } from "next";
import { getTranslations, setRequestLocale } from "next-intl/server";
import { DashboardClient } from "@/components/DashboardClient";
import { LocaleSwitcher } from "@/components/LocaleSwitcher";
import { Link } from "@/i18n/navigation";

type Params = { locale: string; id: string };

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  return { robots: { index: false, follow: false } };
}

export default async function DashboardPage({ params }: { params: Promise<Params> }) {
  const { locale, id } = await params;
  setRequestLocale(locale);
  const common = await getTranslations({ locale, namespace: "common" });
  const t = await getTranslations({ locale, namespace: "dashboard" });

  return (
    <main className="min-h-screen">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-4">
          <span className="font-semibold text-slate-900">{common("appName")}</span>
          <LocaleSwitcher />
        </div>
      </header>
      <div className="mx-auto mt-6 max-w-3xl px-4">
        <Link
          className="inline-flex min-h-11 items-center gap-2 rounded-md text-sm font-medium text-slate-700 transition-colors hover:text-slate-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 active:translate-x-[-2px]"
          href="/"
          aria-label={t("newScan")}
        >
          <span aria-hidden="true" className="text-lg">←</span>
          {t("newScan")}
        </Link>
      </div>
      <h1 className="mx-auto mt-2 max-w-3xl px-4 text-2xl font-semibold text-slate-900">
        {t("title")}
      </h1>
      <p className="mx-auto mt-1 max-w-3xl px-4 text-sm text-slate-600">{t("intro")}</p>
      <DashboardClient id={id} />
    </main>
  );
}
