import { useStore, useT, type Page } from "../state/store";
import { Icon } from "./Icon";
import type { MessageKey } from "../i18n";

const ITEMS: { page: Page; icon: string; key: MessageKey }[] = [
  { page: "home", icon: "home", key: "nav.home" },
  { page: "profiles", icon: "profiles", key: "nav.profiles" },
  { page: "explore", icon: "explore", key: "nav.explore" },
  { page: "wardrobe", icon: "shirt", key: "nav.wardrobe" },
  { page: "accounts", icon: "accounts", key: "nav.accounts" },
  { page: "downloads", icon: "downloads", key: "nav.downloads" },
  { page: "console", icon: "console", key: "nav.console" },
  { page: "settings", icon: "settings", key: "nav.settings" },
];

export function Sidebar() {
  const t = useT();
  const page = useStore((s) => s.page);
  const setPage = useStore((s) => s.setPage);
  const phase = useStore((s) => s.phase);
  return (
    <nav
      aria-label={t("nav.main")}
      className="flex w-56 shrink-0 flex-col gap-1 border-r border-border bg-surface-1 p-3"
    >
      <div className="mb-4 flex items-center gap-3 px-2 pt-2">
        <img src="/rixs-icon.svg" alt="" width={36} height={36} className="rounded-md" />
        <div className="leading-tight">
          <div className="text-lg font-extrabold tracking-tight">RIXS</div>
          <div className="text-[10px] font-bold tracking-[0.3em] text-accent">CLIENT</div>
        </div>
      </div>
      {ITEMS.map((item) => {
        const active = page === item.page;
        const busy = item.page === "downloads" && phase !== "idle" && phase !== "playing";
        return (
          <button
            key={item.page}
            type="button"
            aria-current={active ? "page" : undefined}
            onClick={() => setPage(item.page)}
            className={`flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition ${
              active ? "bg-surface-3 text-fg" : "text-fg-muted hover:bg-surface-2 hover:text-fg"
            }`}
          >
            <Icon name={item.icon} size={18} className={active ? "text-accent" : ""} />
            {t(item.key)}
            {busy && (
              <span
                className="ml-auto h-2 w-2 animate-pulse rounded-full bg-accent"
                aria-hidden="true"
              />
            )}
          </button>
        );
      })}
    </nav>
  );
}
