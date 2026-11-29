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
        className="rounded-xl border border-white/10 bg-black/40 px-8 py-4 text-base font-bold transition hover:bg-black/60"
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
        className={`group relative min-w-64 overflow-hidden rounded-xl bg-gradient-to-br from-accent to-accent-strong px-12 py-4 text-xl font-black uppercase tracking-[0.2em] text-on-accent shadow-[0_10px_40px_color-mix(in_srgb,var(--rx-accent)_45%,transparent)] transition duration-300 hover:-translate-y-0.5 hover:shadow-[0_16px_60px_color-mix(in_srgb,var(--rx-accent)_65%,transparent)] active:translate-y-0 active:scale-[0.98] disabled:cursor-default disabled:hover:translate-y-0 ${busy ? "" : "rx-sheen rx-pulse"}`}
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
