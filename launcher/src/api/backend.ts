import { invoke, isTauri } from "@tauri-apps/api/core";
import { listen, type UnlistenFn } from "@tauri-apps/api/event";
import type {
  ContentEntry,
  DropResult,
  InstallPlan,
  OptiFineJar,
  ProjectDetails,
  ProjectKind,
  SearchQuery,
  SearchResults,
  SkinEntry,
  UpdateInfo,
  ImportSummary,
  LauncherUpdate,
  Account,
  AccountsFile,
  CoreInfo,
  DeviceCodeInfo,
  GameExit,
  GameStatus,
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
  onStatus?: (status: GameStatus) => void;
}

/** Tudo que a interface pede ao lado Rust. */
export interface Backend {
  coreInfo(): Promise<CoreInfo>;
  checkUpdate(): Promise<LauncherUpdate>;
  installUpdate(): Promise<void>;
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
  // Conteúdo
  modrinthSearch(query: SearchQuery): Promise<SearchResults>;
  modrinthProject(id: string, kind: ProjectKind): Promise<ProjectDetails>;
  contentList(profileId: string, kind: ProjectKind): Promise<ContentEntry[]>;
  contentPlan(
    profileId: string,
    projectId: string,
    kind: ProjectKind,
    versionId?: string | null,
  ): Promise<InstallPlan>;
  contentApply(profileId: string, plan: InstallPlan): Promise<string[]>;
  contentSetEnabled(profileId: string, fileName: string, enabled: boolean): Promise<void>;
  contentRemove(profileId: string, kind: ProjectKind, fileName: string): Promise<void>;
  contentUpdates(profileId: string, kind: ProjectKind): Promise<UpdateInfo[]>;
  contentRevert(profileId: string, kind: ProjectKind, fileName: string): Promise<void>;
  resourcePacksSetOrder(profileId: string, order: string[]): Promise<void>;
  addDroppedFiles(profileId: string, paths: string[]): Promise<DropResult[]>;
  modpackInstall(projectId: string): Promise<Profile>;
  optifineFind(): Promise<OptiFineJar[]>;
  importMinecraft(profileId: string): Promise<ImportSummary>;
  optifineInstall(profileId: string, jar: OptiFineJar): Promise<Profile>;
  openUrl(url: string): Promise<void>;
  listSkins(): Promise<SkinEntry[]>;
  importSkin(name: string, dataBase64: string): Promise<string>;
  deleteSkin(file: string): Promise<void>;
}

function tauriBackend(): Backend {
  return {
    coreInfo: () => invoke("core_info"),
    checkUpdate: () => invoke("check_update"),
    installUpdate: () => invoke("install_update"),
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
    modrinthSearch: (query) => invoke("modrinth_search", { query }),
    modrinthProject: (id, kind) => invoke("modrinth_project", { id, kind }),
    contentList: (profileId, kind) => invoke("content_list", { profileId, kind }),
    contentPlan: (profileId, projectId, kind, versionId = null) =>
      invoke("content_plan", { profileId, projectId, kind, versionId }),
    contentApply: (profileId, plan) => invoke("content_apply", { profileId, plan }),
    contentSetEnabled: (profileId, fileName, enabled) =>
      invoke("content_set_enabled", { profileId, fileName, enabled }),
    contentRemove: (profileId, kind, fileName) =>
      invoke("content_remove", { profileId, kind, fileName }),
    contentUpdates: (profileId, kind) => invoke("content_updates", { profileId, kind }),
    contentRevert: (profileId, kind, fileName) =>
      invoke("content_revert", { profileId, kind, fileName }),
    resourcePacksSetOrder: (profileId, order) =>
      invoke("resourcepacks_set_order", { profileId, order }),
    addDroppedFiles: (profileId, paths) => invoke("add_dropped_files", { profileId, paths }),
    modpackInstall: (projectId) => invoke("modpack_install", { projectId }),
    optifineFind: () => invoke("optifine_find"),
    importMinecraft: (profileId) => invoke("import_minecraft", { profileId }),
    optifineInstall: (profileId, jar) => invoke("optifine_install", { profileId, jar }),
    openUrl: (url) => invoke("open_url", { url }),
    listSkins: () => invoke("list_skins"),
    importSkin: (name, dataBase64) => invoke("import_skin", { name, dataBase64 }),
    deleteSkin: (file) => invoke("delete_skin", { file }),
    async subscribe(e) {
      const offs: UnlistenFn[] = await Promise.all([
        listen<PlayPhase>("play-phase", (ev) => e.onPhase(ev.payload)),
        listen<PlayProgress>("play-progress", (ev) => e.onProgress(ev.payload)),
        listen<LogLine>("game-log", (ev) => e.onLog(ev.payload)),
        listen<GameExit>("game-exit", (ev) => e.onExit(ev.payload)),
        listen<GameStatus>("game-status", (ev) => e.onStatus?.(ev.payload)),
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
