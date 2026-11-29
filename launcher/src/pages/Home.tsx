import { motion } from "framer-motion";
import { PlayButton } from "../components/PlayButton";
import { ExitNotice } from "../components/Notices";
import { Icon } from "../components/Icon";
import { useStore, useT } from "../state/store";

const rise = (delay: number) => ({
  initial: { opacity: 0, y: 18 },
  animate: { opacity: 1, y: 0 },
  transition: { duration: 0.7, delay, ease: [0.16, 1, 0.3, 1] as const },
});

export function Home() {
  const t = useT();
  const locale = useStore((s) => s.locale);
  const profiles = useStore((s) => s.profiles);
  const selectedId = useStore((s) => s.selectedProfileId);
  const select = useStore((s) => s.selectProfile);
  const accounts = useStore((s) => s.accounts);
  const phase = useStore((s) => s.phase);
  const gameStatus = useStore((s) => s.gameStatus);
  const setPage = useStore((s) => s.setPage);
  const profile = profiles.find((p) => p.id === selectedId);
  const account = accounts.accounts.find((a) => a.id === accounts.selected);
  const busy = phase !== "idle";
  const needsOptifine = profile?.kind === "rixs" && !profile.loaderVersion;

  return (
    <div className="relative flex h-full min-h-[34rem] flex-col">
      {/* Hero */}
      <div className="relative flex flex-1 flex-col items-center justify-center px-8 pt-8">
        <motion.div {...rise(0.05)} className="relative">
          <motion.div
            className="absolute -inset-10 rounded-full bg-accent blur-3xl"
            animate={{ opacity: [0.18, 0.32, 0.18] }}
            transition={{ duration: 4, repeat: Infinity, ease: "easeInOut" }}
          />
          <motion.div
            className="absolute -inset-5 rounded-[2rem] border border-accent/30"
            animate={{ rotate: 360 }}
            transition={{ duration: 18, repeat: Infinity, ease: "linear" }}
            style={{ borderStyle: "dashed" }}
          />
          <img
            src="/rixs-icon.svg"
            alt=""
            width={112}
            height={112}
            className="relative rounded-3xl shadow-[0_20px_60px_rgba(0,0,0,0.6)]"
          />
        </motion.div>
        <motion.h1
          {...rise(0.15)}
          className="rx-text-glow mt-8 text-5xl font-black tracking-[0.18em]"
        >
          RIXS <span className="text-accent">CLIENT</span>
        </motion.h1>
        <motion.p {...rise(0.25)} className="mt-2 text-sm uppercase tracking-[0.4em] text-fg-muted">
          {t("app.slogan")}
        </motion.p>
      </div>

      {/* Barra de jogo */}
      <motion.div {...rise(0.35)} className="relative mx-auto mb-6 w-full max-w-4xl px-8">
        <div className="rx-glass flex flex-wrap items-end gap-4 rounded-2xl p-4 shadow-[0_20px_60px_rgba(0,0,0,0.45)]">
          <label className="flex min-w-56 flex-1 flex-col gap-1 text-left">
            <span className="text-[10px] font-bold uppercase tracking-[0.25em] text-fg-muted">
              {t("home.profile")}
            </span>
            <select
              value={selectedId ?? ""}
              disabled={busy}
              onChange={(e) => select(e.target.value)}
              className="rounded-lg border border-white/10 bg-black/40 px-3 py-2.5 text-sm transition hover:border-white/20"
            >
              {profiles.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} · {p.minecraftVersion}
                </option>
              ))}
            </select>
          </label>
          <div className="flex min-w-48 flex-col gap-1 text-left">
            <span className="text-[10px] font-bold uppercase tracking-[0.25em] text-fg-muted">
              {t("home.account")}
            </span>
            <button
              type="button"
              onClick={() => setPage("accounts")}
              className="flex items-center gap-2 rounded-lg border border-white/10 bg-black/40 px-3 py-2.5 text-sm transition hover:border-white/20 hover:bg-black/60"
            >
              <Icon name={account?.kind === "microsoft" ? "microsoft" : "user"} size={16} />
              {account ? account.name : t("home.noAccount")}
              {account && (
                <span className="ml-auto rounded bg-white/10 px-1.5 text-[10px] font-bold uppercase text-fg-muted">
                  {account.kind === "microsoft"
                    ? t("account.microsoft.badge")
                    : t("account.offline.badge")}
                </span>
              )}
            </button>
          </div>
          <div className="ml-auto">
            <PlayButton />
          </div>
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-2 px-1 text-xs text-fg-muted">
          <span>
            {profile?.lastPlayedAt
              ? t("home.lastPlayed", {
                  when: new Date(profile.lastPlayedAt * 1000).toLocaleString(locale),
                })
              : t("home.neverPlayed")}
            {" · "}
            {t("home.tip")}
          </span>
          {phase === "playing" && gameStatus && (
            <span role="status" className="flex items-center gap-2 font-medium text-success">
              <span className="h-2 w-2 animate-pulse rounded-full bg-success" />
              {gameStatus.state === "server"
                ? t("play.statusServer", { server: gameStatus.server ?? "" })
                : gameStatus.state === "singleplayer"
                  ? t("play.statusSingleplayer")
                  : t("play.statusMenu")}
            </span>
          )}
          {needsOptifine && (
            <button
              type="button"
              onClick={() => setPage("profiles")}
              className="font-semibold text-warning underline-offset-4 hover:underline"
            >
              {t("home.needOptifine")}
            </button>
          )}
        </div>
        <ExitNotice />
      </motion.div>
      <footer className="relative pb-3 text-center text-[11px] text-fg-muted/70">
        {t("legal.notAffiliated")}
      </footer>
    </div>
  );
}
