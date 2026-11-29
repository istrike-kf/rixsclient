import { useEffect } from "react";
import { AnimatePresence, motion } from "framer-motion";
import { Embers } from "./components/fx/Embers";
import { Intro } from "./components/fx/Intro";
import { OfflineBanner } from "./components/Notices";
import { Sidebar } from "./components/Sidebar";
import { TitleBar } from "./components/TitleBar";
import { ErrorState, Skeleton } from "./components/ui";
import { getCurrentWebview } from "@tauri-apps/api/webview";
import { isTauri } from "@tauri-apps/api/core";
import { backend, errorMessage } from "./api/backend";
import { Toaster } from "./components/Toaster";
import { Accounts } from "./pages/Accounts";
import { Explore } from "./pages/Explore";
import { Wardrobe } from "./pages/Wardrobe";
import { Console } from "./pages/Console";
import { Downloads } from "./pages/Downloads";
import { Home } from "./pages/Home";
import { Onboarding } from "./pages/Onboarding";
import { Profiles } from "./pages/Profiles";
import { Settings } from "./pages/Settings";
import { useStore } from "./state/store";
import { translate } from "./i18n";

/** Nos testes automáticos, sem animações (a página aparece na hora). */
const ANIMATE = import.meta.env.MODE !== "test";

const PAGES = {
  home: Home,
  profiles: Profiles,
  explore: Explore,
  wardrobe: Wardrobe,
  accounts: Accounts,
  downloads: Downloads,
  console: Console,
  settings: Settings,
};

export default function App() {
  const status = useStore((s) => s.status);
  const loadError = useStore((s) => s.loadError);
  const settings = useStore((s) => s.settings);
  const locale = useStore((s) => s.locale);
  const page = useStore((s) => s.page);
  const init = useStore((s) => s.init);
  const setOnline = useStore((s) => s.setOnline);
  const setPage = useStore((s) => s.setPage);
  const play = useStore((s) => s.play);

  useEffect(() => {
    void init();
    const on = () => setOnline(true);
    const off = () => setOnline(false);
    window.addEventListener("online", on);
    window.addEventListener("offline", off);
    return () => {
      window.removeEventListener("online", on);
      window.removeEventListener("offline", off);
    };
  }, [init, setOnline]);

  // Tema, cor, escala, idioma e "reduzir animações".
  useEffect(() => {
    const root = document.documentElement;
    root.dataset.theme = settings.theme;
    root.dataset.accent = settings.accent;
    root.dataset.reduceMotion = String(settings.reduceMotion);
    root.lang = locale;
    root.style.fontSize = `${settings.uiScale}%`;
  }, [settings.theme, settings.accent, settings.reduceMotion, settings.uiScale, locale]);

  // Atalhos: Ctrl+Enter joga, Ctrl+, abre as configurações.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (!(e.ctrlKey || e.metaKey)) return;
      if (e.key === "Enter") {
        e.preventDefault();
        void play();
      } else if (e.key === ",") {
        e.preventDefault();
        setPage("settings");
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [play, setPage]);

  // Arrastar .jar, .zip ou .mrpack para a janela instala no perfil selecionado.
  useEffect(() => {
    if (!isTauri()) return;
    let off: (() => void) | undefined;
    void getCurrentWebview()
      .onDragDropEvent(async (event) => {
        if (event.payload.type !== "drop") return;
        const { selectedProfileId, toast, refreshProfiles, locale } = useStore.getState();
        if (!selectedProfileId) return;
        try {
          const results = await backend().addDroppedFiles(selectedProfileId, event.payload.paths);
          for (const r of results) {
            toast(
              r.ok
                ? translate(locale, "drop.added", { file: r.file })
                : translate(locale, "drop.failed", { file: r.file, reason: r.message }),
              r.ok ? "success" : "error",
            );
          }
          if (results.some((r) => r.profile)) await refreshProfiles();
        } catch (e) {
          toast(errorMessage(e), "error");
        }
      })
      .then((unlisten) => (off = unlisten));
    return () => off?.();
  }, []);

  const Page = PAGES[page];
  return (
    <div className="relative flex h-full flex-col text-fg">
      <Embers reduceMotion={settings.reduceMotion} />
      <Intro skip={!ANIMATE || settings.reduceMotion || navigator.webdriver} />
      <Toaster />
      <TitleBar />
      <OfflineBanner />
      {status === "loading" && (
        <div className="flex flex-1 gap-4 p-6" aria-busy="true">
          <Skeleton className="h-full w-56" />
          <div className="flex flex-1 flex-col gap-4">
            <Skeleton className="h-10 w-64" />
            <Skeleton className="h-40 w-full" />
          </div>
        </div>
      )}
      {status === "error" && (
        <div className="p-8">
          <ErrorState message={loadError ?? ""} onRetry={() => void init()} />
        </div>
      )}
      {status === "ready" &&
        (settings.onboardingCompleted ? (
          <div className="flex min-h-0 flex-1">
            <Sidebar />
            <main className="relative min-w-0 flex-1 overflow-y-auto">
              {ANIMATE ? (
                <AnimatePresence mode="wait">
                  <motion.div
                    key={page}
                    className="h-full"
                    initial={{ opacity: 0, y: 14, filter: "blur(6px)" }}
                    animate={{ opacity: 1, y: 0, filter: "blur(0px)" }}
                    exit={{ opacity: 0, y: -10, filter: "blur(6px)" }}
                    transition={{ duration: 0.28, ease: [0.16, 1, 0.3, 1] }}
                  >
                    <Page />
                  </motion.div>
                </AnimatePresence>
              ) : (
                <Page />
              )}
            </main>
          </div>
        ) : (
          <main className="min-h-0 flex-1 overflow-y-auto">
            <Onboarding />
          </main>
        ))}
    </div>
  );
}
