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
      className="relative z-10 flex w-60 shrink-0 flex-col border-r border-line bg-ink/80"
    >
      <div className="px-5 pb-6 pt-5">
        <img src="/rixs-logo.svg" alt="Rixs Client" width={138} height={52} draggable={false} />
      </div>
      <div className="flex flex-col gap-0.5 px-3">
        {ITEMS.map((item) => {
          const active = page === item.page;
          const busy = item.page === "downloads" && phase !== "idle" && phase !== "playing";
          return (
            <button
              key={item.page}
              type="button"
              aria-current={active ? "page" : undefined}
              onClick={() => setPage(item.page)}
              className={`group relative flex items-center gap-3 px-4 py-2.5 font-display text-[12px] font-semibold uppercase tracking-[0.14em] transition-colors duration-150 ${
                active ? "text-fg" : "text-fg-muted hover:text-fg"
              }`}
            >
              {active && (
                <motion.span
                  layoutId="rx-nav-active"
                  className="absolute inset-0 bg-gradient-to-r from-accent/15 via-accent/5 to-transparent"
                  transition={{ type: "tween", duration: 0.22, ease: [0.2, 0.8, 0.2, 1] }}
                >
                  <span className="rx-slash-mark absolute left-1 top-1/2 h-6 -translate-y-1/2" />
                </motion.span>
              )}
              <Icon
                name={item.icon}
                size={17}
                className={`relative transition-colors duration-150 ${active ? "text-accent" : "group-hover:text-fg"}`}
              />
              <span className="relative">{t(item.key)}</span>
              {busy && (
                <span
                  className="relative ml-auto h-2 w-2 animate-pulse bg-accent"
                  style={{ clipPath: "polygon(30% 0, 100% 0, 70% 100%, 0 100%)" }}
                  aria-hidden="true"
                />
              )}
            </button>
          );
        })}
      </div>
      <div className="rx-stripes relative mt-auto overflow-hidden border-t border-line px-5 py-4">
        <p className="rx-display flex items-center gap-2 text-[10px] tracking-[0.3em] text-fg-muted">
          <span className="h-0.5 w-4 bg-accent" aria-hidden="true" />
          {t("app.slogan")}
        </p>
      </div>
    </nav>
  );
}
