import { useQuery } from "@tanstack/react-query";
import { motion } from "framer-motion";
import { useMemo } from "react";
import { fetchCoreInfo } from "./core";
import { detectLocale, translate, type MessageKey } from "./i18n";

export default function App() {
  const locale = useMemo(() => detectLocale(), []);
  const t = (key: MessageKey) => translate(locale, key);
  const info = useQuery({ queryKey: ["core-info"], queryFn: fetchCoreInfo });

  return (
    <main className="flex h-full flex-col items-center justify-center gap-8 p-8">
      <motion.img
        src="/rixs-icon.svg"
        alt=""
        width={128}
        height={128}
        className="rounded-xl shadow-[var(--rx-shadow-lg)]"
        initial={{ opacity: 0, scale: 0.9 }}
        animate={{ opacity: 1, scale: 1 }}
        transition={{ duration: 0.25, ease: "easeOut" }}
      />
      <div className="text-center">
        <h1 className="text-4xl font-extrabold tracking-tight">{t("app.launcher")}</h1>
        <p className="mt-2 text-lg text-fg-muted">{t("app.slogan")}</p>
      </div>

      <button
        type="button"
        className="rounded-lg bg-accent-strong px-12 py-4 text-xl font-bold tracking-wide text-on-accent uppercase transition-transform duration-[var(--rx-duration-fast)] hover:scale-[1.03] active:scale-[0.98]"
        disabled
        title={t("home.hello")}
      >
        {t("common.play")}
      </button>

      <p className="text-sm text-fg-muted" aria-live="polite">
        {info.isPending
          ? t("common.loading")
          : info.data
            ? `rixs-core ${info.data.coreVersion} · ${info.data.os}/${info.data.arch}`
            : "rixs-core: modo navegador"}
      </p>

      <footer className="absolute bottom-4 max-w-xl text-center text-xs text-fg-muted">
        {t("legal.notAffiliated")}
      </footer>
    </main>
  );
}
