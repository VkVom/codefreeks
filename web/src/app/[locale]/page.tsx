import { getTranslations, setRequestLocale } from "next-intl/server";
import Image from "next/image";
import { LocaleSwitcher } from "@/components/LocaleSwitcher";
import { LiveDashboard } from "@/components/LiveDashboard";

type Params = { locale: string };

export default async function HomePage({ params }: { params: Promise<Params> }) {
  const { locale } = await params;
  setRequestLocale(locale);
  const common = await getTranslations({ locale, namespace: "common" });
  const t = await getTranslations({ locale, namespace: "landing" });

  return (
    <main className="min-h-screen">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-4">
          <span className="brand-lockup">
            <Image src="/scamly_logo.jpeg" alt="Scamly logo" width={32} height={32} />
            <span>{common("appName")}</span>
          </span>
          <LocaleSwitcher />
        </div>
      </header>

      <section className="hero-shell">
        <div className="hero-copy">
          <p className="eyebrow">{t("eyebrow")}</p>
          <h1>{t("heroLineOne")}<br /><span>{t("heroLineTwo")}</span></h1>
          <p>{t("heroDescription")}</p>
        </div>
        <div className="flow-note" aria-label={t("flowLabel")}>
          <span><b>01</b> {t("stepOne")}</span>
          <i aria-hidden="true">→</i>
          <span><b>02</b> {t("stepTwo")}</span>
          <i aria-hidden="true">→</i>
          <span><b>03</b> {t("stepThree")}</span>
        </div>
      </section>

      <LiveDashboard />

      <footer className="border-t border-slate-200 bg-white py-6">
        <p className="footer-note">{t("footerPrivacy")}</p>
      </footer>
    </main>
  );
}
