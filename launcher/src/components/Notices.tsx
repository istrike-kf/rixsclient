import type { MessageKey } from "../i18n";
import { useStore, useT } from "../state/store";
import { Icon } from "./Icon";

export function OfflineBanner() {
  const t = useT();
  const online = useStore((s) => s.online);
  if (online) return null;
  return (
    <div
      role="status"
      className="flex items-center gap-2 border-b border-line bg-surface-2 px-4 py-2 text-sm text-warning"
    >
      <Icon name="wifiOff" size={16} />
      {t("state.offlineBanner")}
    </div>
  );
}

/** Aviso quando o jogo fecha com erro ou não consegue abrir. */
export function ExitNotice() {
  const t = useT();
  const exit = useStore((s) => s.lastExit);
  const error = useStore((s) => s.playError);
  const dismiss = useStore((s) => s.dismissExit);
  const setPage = useStore((s) => s.setPage);
  if (!error && !exit?.crashed) return null;
  const title = error ? t("play.errorTitle") : t("play.crashTitle");
  const body = error
    ? error
    : exit?.crashReport
      ? t("play.crashBody", { code: exit.code ?? "?", path: exit.crashReport })
      : t("play.crashNoReport", { code: exit?.code ?? "?" });
  return (
    <div
      role="alert"
      className="rx-cut mx-auto mt-6 flex w-full max-w-2xl items-start gap-3 border border-l-[3px] border-error/40 !border-l-error bg-surface-1 p-4"
    >
      <Icon name="alert" className="mt-0.5 shrink-0 text-error" />
      <div className="min-w-0 flex-1">
        <p className="font-semibold">{title}</p>
        <p className="break-words text-sm text-fg-muted">{body}</p>
        {!error && exit?.diagnosis && (
          <div className="mt-3 rounded-md border border-warning/30 bg-warning/10 p-3 text-sm">
            <p className="font-semibold text-warning">
              {t(`crash.${exit.diagnosis}.title` as MessageKey)}
            </p>
            <p className="mt-1 text-fg">{t(`crash.${exit.diagnosis}.advice` as MessageKey)}</p>
          </div>
        )}
        <button
          type="button"
          onClick={() => setPage("console")}
          className="mt-2 text-sm font-medium text-accent hover:underline"
        >
          {t("nav.console")}
        </button>
      </div>
      <button
        type="button"
        aria-label={t("common.close")}
        onClick={dismiss}
        className="text-fg-muted hover:text-fg"
      >
        <Icon name="close" size={16} />
      </button>
    </div>
  );
}
