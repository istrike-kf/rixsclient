import { useStore, useT } from "../state/store";

/** Botão JOGAR com os estados: baixando → verificando → abrindo → jogando. */
export function PlayButton() {
  const t = useT();
  const phase = useStore((s) => s.phase);
  const progress = useStore((s) => s.progress);
  const hasAccount = useStore((s) => s.accounts.selected !== null);
  const hasProfile = useStore((s) => s.selectedProfileId !== null);
  const play = useStore((s) => s.play);
  const cancel = useStore((s) => s.cancelPlay);
  const setPage = useStore((s) => s.setPage);

  const pct =
    progress && progress.totalBytes > 0
      ? Math.min(100, Math.round((progress.bytes / progress.totalBytes) * 100))
      : 0;
  let label = t("common.play");
  if (phase === "downloading") label = t("play.downloading", { pct });
  if (phase === "verifying") label = t("play.verifying");
  if (phase === "launching") label = t("play.launching");
  if (phase === "playing") label = t("play.playing");

  if (!hasAccount) {
    return (
      <button
        type="button"
        onClick={() => setPage("accounts")}
        className="rounded-xl border border-border bg-surface-2 px-10 py-5 text-lg font-bold"
      >
        {t("play.needAccount")}
      </button>
    );
  }

  const busy = phase !== "idle";
  return (
    <div className="flex flex-col items-center gap-3">
      <button
        type="button"
        data-testid="play-button"
        data-phase={phase}
        disabled={busy || !hasProfile}
        onClick={() => void play()}
        aria-live="polite"
        className="relative min-w-80 overflow-hidden rounded-xl bg-accent-strong px-14 py-5 text-2xl font-extrabold uppercase tracking-wider text-on-accent shadow-[var(--rx-shadow-lg)] transition hover:brightness-110 active:scale-[0.99] disabled:cursor-default disabled:hover:brightness-100"
      >
        {phase === "downloading" && (
          <span
            className="absolute inset-y-0 left-0 bg-white/20 transition-[width]"
            style={{ width: `${pct}%` }}
            aria-hidden="true"
          />
        )}
        <span className="relative">{label}</span>
      </button>
      {phase === "downloading" && (
        <button
          type="button"
          onClick={() => void cancel()}
          className="text-sm text-fg-muted underline-offset-4 hover:underline"
        >
          {t("play.cancel")}
        </button>
      )}
    </div>
  );
}
