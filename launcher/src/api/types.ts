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
};

export function newProfile(partial: Partial<Profile> = {}): Profile {
  return {
    schemaVersion: 1,
    id: "",
    name: "",
    kind: "vanilla",
    minecraftVersion: "1.8.9",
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
    createdAt: 0,
    lastPlayedAt: null,
    ...partial,
  };
}
