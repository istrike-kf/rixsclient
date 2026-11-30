// Tipos espelhando o lado Rust (serde camelCase).

export type AccountKind = "microsoft" | "offline";

export interface Account {
  id: string;
  kind: AccountKind;
  name: string;
  uuid: string;
}

export interface AccountsFile {
  schemaVersion: number;
  selected: string | null;
  accounts: Account[];
}

export type JvmPreset = "balanced" | "low-end" | "modern-zgc" | "custom";
export type ProfileKind = "rixs" | "vanilla";

export interface Profile {
  schemaVersion: number;
  id: string;
  name: string;
  kind: ProfileKind;
  minecraftVersion: string;
  loader: string;
  loaderVersion: string | null;
  icon: string;
  color: string;
  ramMinMb: number;
  ramMaxMb: number;
  jvmPreset: JvmPreset;
  extraJvmArgs: string[];
  extraGameArgs: string[];
  resolution: [number, number] | null;
  fullscreen: boolean;
  quickPlay: string | null;
  pinned: boolean;
  potatoMode: boolean;
  createdAt: number;
  lastPlayedAt: number | null;
}

export type Theme = "dark" | "light" | "system";
export type Accent = "rixs" | "carmim" | "brasa";

export interface Settings {
  schemaVersion: number;
  locale: string | null;
  theme: Theme;
  accent: Accent;
  concurrentDownloads: number;
  onLaunch: "keep" | "minimize" | "close";
  updateChannel: "stable" | "beta" | "nightly";
  onboardingCompleted: boolean;
  lastProfile: string | null;
  reduceMotion: boolean;
  uiScale: number;
  cape: string;
  hat: string;
  wings: string;
  skin: string | null;
  skinModel: "classic" | "slim";
}

export interface SkinEntry {
  file: string;
  dataUrl: string;
}

export interface SystemInfo {
  totalRamMb: number;
  cpuCores: number;
  cpuName: string;
  os: string;
  arch: string;
  recommendedRamMb: number;
  lowEnd: boolean;
}

export interface LauncherUpdate {
  enabled: boolean;
  version: string | null;
  notes: string | null;
}

export interface CoreInfo {
  product: string;
  launcher: string;
  coreVersion: string;
  os: string;
  arch: string;
  dataDir: string;
}

export type PlayPhase = "idle" | "downloading" | "verifying" | "launching" | "playing";

export interface PlayProgress {
  doneFiles: number;
  totalFiles: number;
  bytes: number;
  totalBytes: number;
}

export type LogLevel = "debug" | "info" | "warn" | "error" | "plain";

export interface LogLine {
  level: LogLevel;
  text: string;
}

export interface GameExit {
  code: number | null;
  crashed: boolean;
  crashReport: string | null;
  /** Causa reconhecida pelo analisador de crash (memory, video, mixin...). */
  diagnosis?: string | null;
  error: string | null;
}

export interface DeviceCodeInfo {
  userCode: string;
  verificationUri: string;
  expiresIn: number;
}

export const DEFAULT_SETTINGS: Settings = {
  schemaVersion: 1,
  locale: null,
  theme: "dark",
  accent: "rixs",
  concurrentDownloads: 16,
  onLaunch: "keep",
  updateChannel: "stable",
  onboardingCompleted: false,
  lastProfile: null,
  reduceMotion: false,
  uiScale: 100,
  cape: "rixs",
  hat: "none",
  wings: "none",
  skin: null,
  skinModel: "classic",
};

export function newProfile(partial: Partial<Profile> = {}): Profile {
  return {
    schemaVersion: 1,
    id: "",
    name: "",
    kind: "vanilla",
    minecraftVersion: "1.8.9",
    loader: "vanilla",
    loaderVersion: null,
    icon: "grass",
    color: "#FF2E4D",
    ramMinMb: 512,
    ramMaxMb: 2048,
    jvmPreset: "balanced",
    extraJvmArgs: [],
    extraGameArgs: [],
    resolution: null,
    fullscreen: false,
    quickPlay: null,
    pinned: false,
    potatoMode: false,
    createdAt: 0,
    lastPlayedAt: null,
    ...partial,
  };
}

// ---------- Conteúdo (Fase 4) ----------

export type ProjectKind = "mod" | "resourcepack" | "modpack";
export type SortBy = "relevance" | "downloads" | "updated" | "newest";

export interface SearchQuery {
  query: string;
  kind: ProjectKind;
  category: string | null;
  sort: SortBy;
  offset: number;
  limit: number;
}

// Os tipos do Modrinth vêm como a API manda (snake_case).
export interface SearchHit {
  project_id: string;
  slug: string;
  title: string;
  description: string;
  project_type: string;
  icon_url: string | null;
  downloads: number;
  categories: string[];
  author: string;
  date_modified: string;
}

export interface SearchResults {
  hits: SearchHit[];
  offset: number;
  limit: number;
  total_hits: number;
}

export interface ModrinthProject {
  id: string;
  slug: string;
  title: string;
  description: string;
  body: string;
  project_type: string;
  icon_url: string | null;
  downloads: number;
  gallery: { url: string; title: string | null }[];
  license: { id: string; name: string } | null;
  source_url: string | null;
}

export interface ModrinthVersion {
  id: string;
  project_id: string;
  name: string;
  version_number: string;
  changelog: string | null;
  game_versions: string[];
  loaders: string[];
  dependencies: { project_id: string | null; version_id: string | null; dependency_type: string }[];
  date_published: string;
  files: {
    hashes: { sha1: string };
    url: string;
    filename: string;
    primary: boolean;
    size: number;
  }[];
}

export interface ProjectDetails {
  project: ModrinthProject;
  versions: ModrinthVersion[];
}

export interface ContentEntry {
  kind: ProjectKind;
  fileName: string;
  title: string;
  enabled: boolean;
  size: number;
  projectId: string | null;
  versionNumber: string | null;
  iconUrl: string | null;
  packIcon: string | null;
  description: string | null;
  canRevert: boolean;
}

export interface PlanItem {
  projectId: string;
  title: string;
  iconUrl: string | null;
  version: ModrinthVersion;
  reason: "requested" | "dependency";
}

export interface InstallPlan {
  kind: ProjectKind;
  items: PlanItem[];
  conflicts: string[];
  optional: string[];
}

export interface UpdateInfo {
  fileName: string;
  title: string;
  current: string | null;
  latest: ModrinthVersion;
}

export interface OptiFineJar {
  path: string;
  version: string;
}

export interface DropResult {
  file: string;
  ok: boolean;
  message: string;
  profile: Profile | null;
}

/** Loader que vale de fato (o Rixs Client sempre usa Legacy Fabric). */
export function effectiveLoader(p: Profile): string {
  return p.kind === "rixs" ? "legacy-fabric" : p.loader;
}

export interface GameStatus {
  state: "menu" | "singleplayer" | "server";
  server: string | null;
  clientVersion: string | null;
}

export interface ImportSummary {
  servers: boolean;
  options: boolean;
  resourcePacks: number;
}
