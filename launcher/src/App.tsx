import { useEffect } from "react";
import { OfflineBanner } from "./components/Notices";
import { Sidebar } from "./components/Sidebar";
import { TitleBar } from "./components/TitleBar";
import { ErrorState, Skeleton } from "./components/ui";
import { Accounts } from "./pages/Accounts";
import { Console } from "./pages/Console";
import { Downloads } from "./pages/Downloads";
import { Home } from "./pages/Home";
import { Onboarding } from "./pages/Onboarding";
import { Profiles } from "./pages/Profiles";
import { Settings } from "./pages/Settings";
import { useStore } from "./state/store";

const PAGES = {
  home: Home,
  profiles: Profiles,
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

  const Page = PAGES[page];
  return (
    <div className="flex h-full flex-col bg-bg text-fg">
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
            <main className="min-w-0 flex-1 overflow-y-auto">
              <Page />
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
