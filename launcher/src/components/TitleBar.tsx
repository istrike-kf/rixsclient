import { getCurrentWindow } from "@tauri-apps/api/window";
import { isTauri } from "@tauri-apps/api/core";
import { useT } from "../state/store";
import { Icon } from "./Icon";

/** Barra de título própria (a janela não tem moldura do sistema). */
export function TitleBar() {
  const t = useT();
  const win = isTauri() ? getCurrentWindow() : null;
  const btn = "grid h-9 w-11 place-items-center text-fg-muted hover:bg-surface-2 hover:text-fg";
  return (
    <header
      data-tauri-drag-region
      className="relative z-10 flex h-9 shrink-0 select-none items-center justify-between border-b border-line bg-ink"
    >
      <div
        data-tauri-drag-region
        className="flex items-center gap-2.5 pl-3 font-display text-[10px] font-semibold uppercase tracking-[0.24em] text-fg-muted"
      >
        <img src="/rixs-symbol.svg" alt="" width={16} height={16} />
        {t("app.launcher")}
      </div>
      {win && (
        <div className="flex">
          <button
            type="button"
            className={btn}
            aria-label={t("titlebar.minimize")}
            onClick={() => void win.minimize()}
          >
            <Icon name="minimize" size={14} />
          </button>
          <button
            type="button"
            className={btn}
            aria-label={t("titlebar.maximize")}
            onClick={() => void win.toggleMaximize()}
          >
            <Icon name="maximize" size={12} />
          </button>
          <button
            type="button"
            className={`${btn} hover:!bg-error hover:!text-white`}
            aria-label={t("titlebar.close")}
            onClick={() => void win.close()}
          >
            <Icon name="close" size={14} />
          </button>
        </div>
      )}
    </header>
  );
}
