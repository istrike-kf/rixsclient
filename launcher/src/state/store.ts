import { create } from "zustand";
import { backend, errorMessage } from "../api/backend";
import {
  DEFAULT_SETTINGS,
  type AccountsFile,
  type CoreInfo,
  type GameExit,
  type GameStatus,
  type LogLine,
  type PlayPhase,
  type PlayProgress,
  type Profile,
  type Settings,
  type SystemInfo,
} from "../api/types";
import { resolveLocale, translate, type Locale, type MessageKey, type Vars } from "../i18n";

export type Page =
  "home" | "profiles" | "explore" | "wardrobe" | "accounts" | "downloads" | "console" | "settings";

export interface Toast {
  id: number;
  text: string;
  tone: "success" | "error" | "info";
}

let toastId = 0;

const MAX_LOG_LINES = 5000;

interface StoreState {
  status: "loading" | "ready" | "error";
  loadError: string | null;
  settings: Settings;
  locale: Locale;
  coreInfo: CoreInfo | null;
  systemInfo: SystemInfo | null;
  accounts: AccountsFile;
  profiles: Profile[];
  selectedProfileId: string | null;
  page: Page;
  online: boolean;
  phase: PlayPhase;
  progress: PlayProgress | null;
  logs: LogLine[];
  lastExit: GameExit | null;
  playError: string | null;
  gameStatus: GameStatus | null;
  toasts: Toast[];

  init(): Promise<void>;
  toast(text: string, tone?: Toast["tone"]): void;
  setPage(page: Page): void;
  setOnline(online: boolean): void;
  updateSettings(patch: Partial<Settings>): Promise<void>;
  refreshAccounts(): Promise<void>;
  refreshProfiles(): Promise<void>;
  selectProfile(id: string): void;
  play(): Promise<void>;
  cancelPlay(): Promise<void>;
  clearLogs(): void;
  dismissExit(): void;
}

let unsubscribe: (() => void) | null = null;

export const useStore = create<StoreState>((set, get) => ({
  status: "loading",
  loadError: null,
  settings: DEFAULT_SETTINGS,
  locale: resolveLocale(null),
  coreInfo: null,
  systemInfo: null,
  accounts: { schemaVersion: 1, selected: null, accounts: [] },
  profiles: [],
  selectedProfileId: null,
  page: "home",
  online: typeof navigator === "undefined" ? true : navigator.onLine,
  phase: "idle",
  progress: null,
  logs: [],
  lastExit: null,
  playError: null,
  gameStatus: null,
  toasts: [],

  toast(text, tone = "info") {
    const id = ++toastId;
    set((s) => ({ toasts: [...s.toasts, { id, text, tone }] }));
    setTimeout(() => set((s) => ({ toasts: s.toasts.filter((t) => t.id !== id) })), 5000);
  },

  async init() {
    set({ status: "loading", loadError: null });
    try {
      const b = backend();
      const [settings, coreInfo, systemInfo, accounts, profiles, phase] = await Promise.all([
        b.getSettings(),
        b.coreInfo(),
        b.systemInfo(),
        b.listAccounts(),
        b.listProfiles(),
        b.playStatus(),
      ]);
      unsubscribe?.();
      unsubscribe = await b.subscribe({
        onPhase: (p) =>
          set({
            phase: p,
            ...(p === "downloading" ? { progress: null } : {}),
            ...(p === "idle" ? { gameStatus: null } : {}),
          }),
        onStatus: (gameStatus) => set({ gameStatus }),
        onProgress: (progress) => set({ progress }),
        onLog: (line) =>
          set((s) => ({
            logs:
              s.logs.length >= MAX_LOG_LINES
                ? [...s.logs.slice(-MAX_LOG_LINES + 1), line]
                : [...s.logs, line],
          })),
        onExit: (exit) => {
          set({ lastExit: exit, playError: exit.error });
          void get().refreshProfiles();
        },
      });
      const selected =
        profiles.find((p) => p.id === settings.lastProfile)?.id ?? profiles[0]?.id ?? null;
      set({
        status: "ready",
        settings,
        locale: resolveLocale(settings.locale),
        coreInfo,
        systemInfo,
        accounts,
        profiles,
        selectedProfileId: selected,
        phase,
      });
    } catch (e) {
      set({ status: "error", loadError: errorMessage(e) });
    }
  },

  setPage: (page) => set({ page }),
  setOnline: (online) => set({ online }),

  async updateSettings(patch) {
    const next = { ...get().settings, ...patch };
    set({ settings: next, locale: resolveLocale(next.locale) });
    const saved = await backend().saveSettings(next);
    set({ settings: saved, locale: resolveLocale(saved.locale) });
  },

  async refreshAccounts() {
    set({ accounts: await backend().listAccounts() });
  },

  async refreshProfiles() {
    const profiles = await backend().listProfiles();
    const current = get().selectedProfileId;
    set({
      profiles,
      selectedProfileId: profiles.some((p) => p.id === current)
        ? current
        : (profiles[0]?.id ?? null),
    });
  },

  selectProfile(id) {
    set({ selectedProfileId: id });
    void get().updateSettings({ lastProfile: id });
  },

  async play() {
    const { selectedProfileId, accounts, phase } = get();
    if (phase !== "idle" || !selectedProfileId || !accounts.selected) return;
    set({ playError: null, lastExit: null, logs: [], progress: null });
    try {
      await backend().play(selectedProfileId, accounts.selected);
    } catch (e) {
      set({ playError: errorMessage(e), phase: "idle" });
    }
  },

  async cancelPlay() {
    await backend().cancelPlay();
  },

  clearLogs: () => set({ logs: [] }),
  dismissExit: () => set({ lastExit: null, playError: null }),
}));

/** Função de tradução no idioma atual. */
export function useT(): (key: MessageKey, vars?: Vars) => string {
  const locale = useStore((s) => s.locale);
  return (key, vars) => translate(locale, key, vars);
}
