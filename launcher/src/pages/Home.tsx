import { PlayButton } from "../components/PlayButton";
import { ExitNotice } from "../components/Notices";
import { Icon } from "../components/Icon";
import { useStore, useT } from "../state/store";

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

  return (
    <div className="relative flex h-full flex-col">
      <div className="pointer-events-none absolute inset-0 overflow-hidden" aria-hidden="true">
        <div className="absolute -top-40 left-1/2 h-[28rem] w-[48rem] -translate-x-1/2 rounded-full bg-accent opacity-[0.08] blur-3xl" />
      </div>
      <div className="relative flex flex-1 flex-col items-center justify-center gap-8 p-8">
        <img
          src="/rixs-icon.svg"
          alt=""
          width={96}
          height={96}
          className="rounded-2xl shadow-[var(--rx-shadow-lg)]"
        />
        <div className="text-center">
          <h1 className="text-4xl font-extrabold tracking-tight">{t("app.name")}</h1>
          <p className="mt-1 text-fg-muted">{t("app.slogan")}</p>
        </div>

        <div className="flex flex-wrap items-end justify-center gap-4">
          <label className="flex flex-col gap-1 text-left">
            <span className="text-xs font-semibold uppercase tracking-wider text-fg-muted">
              {t("home.profile")}
            </span>
            <select
              value={selectedId ?? ""}
              disabled={busy}
              onChange={(e) => select(e.target.value)}
              className="min-w-64 rounded-md border border-border bg-surface-2 px-3 py-2 text-sm"
            >
              {profiles.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} · {p.minecraftVersion}
                </option>
              ))}
            </select>
          </label>
          <div className="flex flex-col gap-1 text-left">
            <span className="text-xs font-semibold uppercase tracking-wider text-fg-muted">
              {t("home.account")}
            </span>
            <button
              type="button"
              onClick={() => setPage("accounts")}
              className="flex min-w-48 items-center gap-2 rounded-md border border-border bg-surface-2 px-3 py-2 text-sm hover:bg-surface-3"
            >
              <Icon name={account?.kind === "microsoft" ? "microsoft" : "user"} size={16} />
              {account ? account.name : t("home.noAccount")}
              {account && (
                <span className="ml-auto rounded bg-surface-3 px-1.5 text-[10px] font-bold uppercase text-fg-muted">
                  {account.kind === "microsoft"
                    ? t("account.microsoft.badge")
                    : t("account.offline.badge")}
                </span>
              )}
            </button>
          </div>
        </div>

        <PlayButton />
        {phase === "playing" && gameStatus && (
          <p role="status" className="-mt-4 text-sm font-medium text-success">
            {gameStatus.state === "server"
              ? t("play.statusServer", { server: gameStatus.server ?? "" })
              : gameStatus.state === "singleplayer"
                ? t("play.statusSingleplayer")
                : t("play.statusMenu")}
          </p>
        )}

        <p className="text-sm text-fg-muted">
          {profile?.lastPlayedAt
            ? t("home.lastPlayed", {
                when: new Date(profile.lastPlayedAt * 1000).toLocaleString(locale),
              })
            : t("home.neverPlayed")}
          {" · "}
          {t("home.tip")}
        </p>
        <ExitNotice />
      </div>
      <footer className="relative pb-3 text-center text-[11px] text-fg-muted">
        {t("legal.notAffiliated")}
      </footer>
    </div>
  );
}
