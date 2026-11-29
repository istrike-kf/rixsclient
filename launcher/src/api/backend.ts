import { invoke, isTauri } from "@tauri-apps/api/core";
import { listen, type UnlistenFn } from "@tauri-apps/api/event";
import type {
  Account,
  AccountsFile,
  CoreInfo,
  DeviceCodeInfo,
  GameExit,
  LogLine,
  PlayPhase,
  PlayProgress,
  Profile,
  Settings,
  SystemInfo,
} from "./types";
import { createMockBackend } from "./mock";

export interface PlayEvents {
  onPhase: (phase: PlayPhase) => void;
  onProgress: (progress: PlayProgress) => void;
  onLog: (line: LogLine) => void;
  onExit: (exit: GameExit) => void;
}

/** Tudo que a interface pede ao lado Rust. */
export interface Backend {
  coreInfo(): Promise<CoreInfo>;
  systemInfo(): Promise<SystemInfo>;
  getSettings(): Promise<Settings>;
  saveSettings(settings: Settings): Promise<Settings>;
  listAccounts(): Promise<AccountsFile>;
  addOfflineAccount(nick: string): Promise<Account>;
  selectAccount(id: string): Promise<Account>;
  removeAccount(id: string): Promise<Account>;
  loginMicrosoftBrowser(): Promise<Account>;
  deviceCodeStart(): Promise<DeviceCodeInfo>;
  deviceCodeFinish(): Promise<Account>;
  listProfiles(): Promise<Profile[]>;
  createProfile(profile: Profile): Promise<Profile>;
  updateProfile(profile: Profile): Promise<Profile>;
  duplicateProfile(id: string, name: string): Promise<Profile>;
  deleteProfile(id: string): Promise<void>;
  play(profileId: string, accountId: string): Promise<void>;
  cancelPlay(): Promise<void>;
  playStatus(): Promise<PlayPhase>;
  subscribe(events: PlayEvents): Promise<() => void>;
}

function tauriBackend(): Backend {
  return {
    coreInfo: () => invoke("core_info"),
    systemInfo: () => invoke("system_info"),
    getSettings: () => invoke("get_settings"),
    saveSettings: (settings) => invoke("save_settings", { settings }),
    listAccounts: () => invoke("list_accounts"),
    addOfflineAccount: (nick) => invoke("add_offline_account", { nick }),
    selectAccount: (id) => invoke("select_account", { id }),
    removeAccount: (id) => invoke("remove_account", { id }),
    loginMicrosoftBrowser: () => invoke("login_microsoft_browser"),
    deviceCodeStart: () => invoke("device_code_start"),
    deviceCodeFinish: () => invoke("device_code_finish"),
    listProfiles: () => invoke("list_profiles"),
    createProfile: (profile) => invoke("create_profile", { profile }),
    updateProfile: (profile) => invoke("update_profile", { profile }),
    duplicateProfile: (id, name) => invoke("duplicate_profile", { id, name }),
    deleteProfile: (id) => invoke("delete_profile", { id }),
    play: (profileId, accountId) => invoke("play", { profileId, accountId }),
    cancelPlay: () => invoke("cancel_play"),
    playStatus: () => invoke("play_status"),
    async subscribe(e) {
      const offs: UnlistenFn[] = await Promise.all([
        listen<PlayPhase>("play-phase", (ev) => e.onPhase(ev.payload)),
        listen<PlayProgress>("play-progress", (ev) => e.onProgress(ev.payload)),
        listen<LogLine>("game-log", (ev) => e.onLog(ev.payload)),
        listen<GameExit>("game-exit", (ev) => e.onExit(ev.payload)),
      ]);
      return () => offs.forEach((off) => off());
    },
  };
}

let current: Backend | null = null;

/** Backend em uso: o do Tauri no app, ou o simulado no navegador e nos testes. */
export function backend(): Backend {
  if (!current) current = isTauri() ? tauriBackend() : createMockBackend();
  return current;
}

/** Troca o backend (usado nos testes). */
export function setBackend(b: Backend | null): void {
  current = b;
}

/** Mensagem de erro legível a partir do que o `invoke` rejeitou. */
export function errorMessage(e: unknown): string {
  if (typeof e === "string") return e;
  if (e instanceof Error) return e.message;
  return String(e);
}
