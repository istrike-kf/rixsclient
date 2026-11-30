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
        className="rx-slant h-16 bg-surface-3 font-display text-sm font-semibold uppercase tracking-[0.18em] text-fg transition duration-150 [--rx-slant:20px] hover:bg-accent-strong hover:text-on-accent"
      >
        {t("play.needAccount")}
      </button>
    );
  }

  const busy = phase !== "idle";
  return (
    <div className="flex flex-col items-center gap-2">
      <div className="group relative">
        {/* Brilho carmim por trás (o clip-path corta sombras do próprio botão). */}
        <span
          aria-hidden="true"
          className={`absolute inset-0 blur-xl transition-opacity duration-300 ${busy ? "opacity-20" : "opacity-40 group-hover:opacity-70"}`}
        >
          <span className="rx-slant block h-full bg-accent [--rx-slant:22px]" />
        </span>
        <button
          type="button"
          data-testid="play-button"
          data-phase={phase}
          disabled={busy || !hasProfile}
          onClick={() => void play()}
          aria-live="polite"
          className={`rx-slant relative h-16 min-w-72 overflow-hidden whitespace-nowrap bg-accent-strong font-display font-semibold uppercase text-on-accent ${busy ? "text-sm tracking-[0.14em]" : "text-xl tracking-[0.32em]"} transition duration-150 ease-out [--rx-slant:22px] hover:bg-accent active:scale-[0.985] disabled:cursor-default disabled:hover:bg-accent-strong ${busy ? "" : "rx-sweep"}`}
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
      </div>
      {phase === "downloading" && (
        <button
          type="button"
          onClick={() => void cancel()}
          className="text-xs font-semibold uppercase tracking-[0.16em] text-fg-muted hover:text-accent"
        >
          {t("play.cancel")}
        </button>
      )}
    </div>
  );
}
