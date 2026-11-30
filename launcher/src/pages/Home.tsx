import { motion } from "framer-motion";
import { PlayButton } from "../components/PlayButton";
import { ExitNotice } from "../components/Notices";
import { Icon } from "../components/Icon";
import { RixsMark } from "../components/Brand";
import { useStore, useT } from "../state/store";

/** Nos testes automáticos, sem animações. */
const ANIMATE = import.meta.env.MODE !== "test";
const EASE = [0.2, 0.8, 0.2, 1] as const;

const rise = (delay: number) =>
  ANIMATE
    ? {
        initial: { opacity: 0, x: -18 },
        animate: { opacity: 1, x: 0 },
        transition: { duration: 0.35, delay, ease: EASE },
      }
    : {};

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

  const label = "text-[10px] font-semibold uppercase tracking-[0.24em] text-fg-muted";
  const control =
    "h-11 w-full rounded-sm border border-line bg-ink/70 px-3 text-sm text-fg transition-colors duration-150 hover:border-line-strong focus:border-accent focus:outline-none";

  return (
    <div className="relative flex h-full min-h-[34rem] flex-col overflow-clip">
      {/* "R/" gigante: o corte atravessa o herói. */}
      <motion.div
        className="pointer-events-none absolute -right-20 top-[-9%] h-[88%]"
        aria-hidden="true"
        {...(ANIMATE
          ? {
              initial: { opacity: 0, x: 60 },
              animate: { opacity: 1, x: 0 },
              transition: { duration: 0.6, ease: EASE },
            }
          : {})}
      >
        <RixsMark
          id="rx-home-mark"
          size="100%"
          glyph="color-mix(in srgb, var(--rx-text) 4%, transparent)"
          slash="var(--rx-accent)"
          className="h-full w-auto"
          slashClassName="drop-shadow-[0_0_24px_var(--rx-accent)]"
        />
      </motion.div>

      {/* Herói */}
      <div className="relative z-[1] flex flex-1 flex-col justify-center px-12 pt-6">
        <motion.p {...rise(0.05)} className={`${label} flex items-center gap-3`}>
          <span className="rx-slash-mark h-4" aria-hidden="true" />
          Minecraft Java {profile?.minecraftVersion ?? "1.8.9"}
        </motion.p>
        <motion.h1 {...rise(0.1)} className="mt-5">
          <img
            src="/rixs-logo.svg"
            alt="Rixs Client"
            width={440}
            height={167}
            draggable={false}
            className="-ml-7 drop-shadow-[0_18px_40px_rgba(0,0,0,0.7)]"
          />
        </motion.h1>
        <motion.p
          {...rise(0.18)}
          className="rx-display mt-4 flex items-center gap-3 text-sm tracking-[0.5em] text-fg"
        >
          <span className="h-[2px] w-10 bg-accent" aria-hidden="true" />
          {t("app.slogan")}
        </motion.p>
      </div>

      {/* Painel de jogo */}
      <motion.div {...rise(0.24)} className="relative z-[1] mb-5 w-full px-10">
        <div className="rx-panel rx-cut rx-cut-lg flex flex-wrap items-center gap-x-6 gap-y-4 !bg-ink/85 py-5 pl-6 pr-5">
          <span
            className="absolute bottom-0 left-0 h-[3px] w-24 bg-accent"
            style={{ clipPath: "polygon(0 0, 100% 0, calc(100% - 3px) 100%, 0 100%)" }}
            aria-hidden="true"
          />
          <label className="flex min-w-56 flex-1 flex-col gap-2 text-left">
            <span className={label}>{t("home.profile")}</span>
            <select
              value={selectedId ?? ""}
              disabled={busy}
              onChange={(e) => select(e.target.value)}
              className={control}
            >
              {profiles.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} · {p.minecraftVersion}
                </option>
              ))}
            </select>
          </label>
          <div className="flex min-w-48 flex-col gap-2 text-left">
            <span className={label}>{t("home.account")}</span>
            <button
              type="button"
              onClick={() => setPage("accounts")}
              className={`${control} flex items-center gap-2`}
            >
              <Icon
                name={account?.kind === "microsoft" ? "microsoft" : "user"}
                size={16}
                className="text-accent"
              />
              {account ? account.name : t("home.noAccount")}
              {account && (
                <span className="ml-auto border border-line px-1.5 py-px text-[9px] font-bold uppercase tracking-[0.14em] text-fg-muted">
                  {account.kind === "microsoft"
                    ? t("account.microsoft.badge")
                    : t("account.offline.badge")}
                </span>
              )}
            </button>
          </div>
          <div className="ml-auto self-end">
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
              <span className="h-2 w-2 animate-pulse bg-success" />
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
      <footer className="relative z-[1] pb-3 text-center text-[11px] text-fg-muted/70">
        {t("legal.notAffiliated")}
      </footer>
    </div>
  );
}
