import { motion } from "framer-motion";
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
      className="relative z-10 flex w-60 shrink-0 flex-col gap-1 border-r border-white/5 bg-black/35 p-3 backdrop-blur-xl"
    >
      <div className="mb-5 flex items-center gap-3 px-2 pt-2">
        <div className="relative">
          <div className="absolute -inset-2 rounded-xl bg-accent opacity-30 blur-lg" />
          <img src="/rixs-icon.svg" alt="" width={38} height={38} className="relative rounded-lg" />
        </div>
        <div className="leading-tight">
          <div className="text-lg font-extrabold tracking-[0.12em]">RIXS</div>
          <div className="text-[10px] font-bold tracking-[0.42em] text-accent">CLIENT</div>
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
            className={`group relative flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
              active ? "text-fg" : "text-fg-muted hover:text-fg"
            }`}
          >
            {active && (
              <motion.span
                layoutId="rx-nav-active"
                className="absolute inset-0 rounded-lg bg-white/[0.07] shadow-[inset_0_0_0_1px_rgba(255,255,255,0.06)]"
                transition={{ type: "spring", stiffness: 420, damping: 34 }}
              >
                <span className="absolute inset-y-2 left-0 w-[3px] rounded-full bg-accent shadow-[0_0_12px_var(--rx-accent)]" />
              </motion.span>
            )}
            <Icon
              name={item.icon}
              size={18}
              className={`relative transition-transform duration-200 group-hover:scale-110 ${active ? "text-accent" : ""}`}
            />
            <span className="relative">{t(item.key)}</span>
            {busy && (
              <span
                className="relative ml-auto h-2 w-2 animate-pulse rounded-full bg-accent"
                aria-hidden="true"
              />
            )}
          </button>
        );
      })}
    </nav>
  );
}
