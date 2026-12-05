import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { Link } from "@/i18n/navigation";
import { getScanRecord } from "@/lib/scans";
import { ResultView } from "@/components/ResultView";

type Params = { id: string };

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  return { robots: { index: false, follow: false } };
}

export default async function SharePage({ params }: { params: Promise<Params> }) {
  const { id } = await params;
  const locale = await getLocale();
  const t = await getTranslations({ locale, namespace: "share" });
  const common = await getTranslations({ locale, namespace: "common" });

  const record = await getScanRecord(id);

  return (
    <main className="min-h-screen">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-4">
          <span className="font-semibold text-slate-900">{common("appName")}</span>
          <Link className="inline-flex min-h-11 items-center gap-2 text-sm font-medium text-blue-700 underline underline-offset-4" href="/">
            <span aria-hidden="true">←</span>
            {t("home")}
          </Link>
        </div>
      </header>

      <div className="mx-auto max-w-3xl px-4 py-8">
        <h1 className="text-2xl font-semibold text-slate-900">{t("title")}</h1>
        <p className="mt-1 text-sm text-slate-600">{t("disclaimer")}</p>

        {!record ? (
          <div className="mt-10 rounded-xl border border-slate-200 bg-white p-6 text-slate-700 shadow-sm">
            {t("notFound")}
          </div>
        ) : (
          <>
            <div className="mt-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="whitespace-pre-wrap break-words text-sm text-slate-800">
                {record.message.bodyText}
              </p>
              <p className="mt-3 text-xs text-slate-500">
                {t("expiresAt", { time: record.expiresAt.toLocaleString() })}
              </p>
              <Link className="mt-2 inline-block text-sm text-blue-700 underline" href={`/dashboard/${record.id}`}>
                {t("openFull")}
              </Link>
            </div>
            <div className="mt-6">
              <ResultView result={record.result} message={record.message} />
            </div>
          </>
        )}
      </div>
    </main>
  );
}
