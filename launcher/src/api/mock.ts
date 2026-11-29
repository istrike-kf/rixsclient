// Backend simulado: deixa a interface funcionar no navegador (pnpm dev) e nos testes,
// sem o Tauri. Imita o comportamento do lado Rust, inclusive os eventos do botão JOGAR.
import type { Backend, PlayEvents } from "./backend";
import { createMockContent } from "./mock-content";
import {
  DEFAULT_SETTINGS,
  newProfile,
  type Account,
  type AccountsFile,
  type PlayPhase,
  type Profile,
  type Settings,
} from "./types";

const NICK = /^[A-Za-z0-9_]{3,16}$/;

function slug(name: string): string {
  const s = name
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-|-$/g, "");
  return s || "perfil";
}

export interface MockOptions {
  /** Atraso dos passos do JOGAR (ms). */
  stepMs?: number;
  /** Simula um crash ao abrir o jogo. */
  crash?: boolean;
}

export function createMockBackend(opts: MockOptions = {}): Backend {
  const step = opts.stepMs ?? 400;
  let settings: Settings = { ...DEFAULT_SETTINGS };
  let accounts: AccountsFile = { schemaVersion: 1, selected: null, accounts: [] };
  let profiles: Profile[] = [];
  let phase: PlayPhase = "idle";
  const listeners = new Set<PlayEvents>();
  const timers: ReturnType<typeof setTimeout>[] = [];

  const emitPhase = (p: PlayPhase) => {
    phase = p;
    listeners.forEach((l) => l.onPhase(p));
  };
  const ensureDefault = () => {
    if (!profiles.some((p) => p.kind === "rixs")) {
      profiles.push(
        newProfile({
          id: "rixs-client-1-8-9",
          name: "Rixs Client 1.8.9",
          kind: "rixs",
          loader: "legacy-fabric",
          icon: "sword",
          pinned: true,
          createdAt: 1,
        }),
      );
    }
  };
  const upsertAccount = (a: Account) => {
    accounts = {
      ...accounts,
      selected: a.id,
      accounts: [...accounts.accounts.filter((x) => x.id !== a.id), a],
    };
    return a;
  };

  const content = createMockContent();
  const skins: { file: string; dataUrl: string }[] = [];
  return {
    ...content,
    listSkins: async () => [...skins],
    importSkin: async (name: string, dataBase64: string) => {
      if (!dataBase64) throw "A skin precisa ser um PNG de 64×64 ou 64×32.";
      const file = `${name.replace(/\.png$/, "")}.png`;
      skins.push({ file, dataUrl: `data:image/png;base64,${dataBase64}` });
      return file;
    },
    deleteSkin: async (file: string) => {
      const i = skins.findIndex((s) => s.file === file);
      if (i >= 0) skins.splice(i, 1);
    },
    modpackInstall: async (projectId: string) => {
      const created = newProfile({
        id: `modpack-${projectId}`,
        name: "PvP Leve",
        loader: "legacy-fabric",
        createdAt: 2,
      });
      profiles.push(created);
      return created;
    },
    optifineInstall: async () => {
      throw "Nenhum OptiFine encontrado na pasta Downloads.";
    },
    checkUpdate: async () => ({ enabled: true, version: null, notes: null }),
    installUpdate: async () => {},
    coreInfo: async () => ({
      product: "Rixs Client",
      launcher: "Rixs Launcher",
      coreVersion: "0.1.0",
      os: "navegador",
      arch: "web",
      dataDir: "(simulado)",
    }),
    systemInfo: async () => ({
      totalRamMb: 8192,
      cpuCores: 4,
      cpuName: "CPU simulada",
      os: "navegador",
      arch: "web",
      recommendedRamMb: 2048,
      lowEnd: true,
    }),
    getSettings: async () => ({ ...settings }),
    saveSettings: async (s) => {
      settings = { ...s };
      return { ...settings };
    },
    listAccounts: async () => structuredClone(accounts),
    addOfflineAccount: async (nick) => {
      if (!NICK.test(nick)) throw "Use 3 a 16 caracteres: letras sem acento, números e _.";
      return upsertAccount({
        id: `offline-${nick.toLowerCase()}`,
        kind: "offline",
        name: nick,
        uuid: "00000000-0000-3000-8000-000000000000",
      });
    },
    selectAccount: async (id) => {
      const a = accounts.accounts.find((x) => x.id === id);
      if (!a) throw "Conta não encontrada.";
      accounts = { ...accounts, selected: id };
      return a;
    },
    removeAccount: async (id) => {
      const a = accounts.accounts.find((x) => x.id === id);
      if (!a) throw "Conta não encontrada.";
      const rest = accounts.accounts.filter((x) => x.id !== id);
      accounts = {
        ...accounts,
        accounts: rest,
        selected: accounts.selected === id ? (rest[0]?.id ?? null) : accounts.selected,
      };
      return a;
    },
    loginMicrosoftBrowser: async () => {
      throw "O login Microsoft ainda não está configurado nesta versão do launcher (falta o client ID do Azure). Por enquanto, use uma conta offline.";
    },
    deviceCodeStart: async () => {
      throw "O login Microsoft ainda não está configurado nesta versão do launcher (falta o client ID do Azure). Por enquanto, use uma conta offline.";
    },
    deviceCodeFinish: async () => {
      throw "O código expirou.";
    },
    listProfiles: async () => {
      ensureDefault();
      return structuredClone(profiles).sort(
        (a, b) =>
          Number(b.pinned) - Number(a.pinned) || (b.lastPlayedAt ?? 0) - (a.lastPlayedAt ?? 0),
      );
    },
    createProfile: async (p) => {
      if (!p.name.trim()) throw "O nome do perfil não pode ficar vazio";
      let id = slug(p.name);
      let n = 2;
      while (profiles.some((x) => x.id === id)) id = `${slug(p.name)}-${n++}`;
      const created = { ...p, name: p.name.trim(), id, createdAt: Date.now() / 1000 };
      profiles.push(created);
      return created;
    },
    updateProfile: async (p) => {
      profiles = profiles.map((x) => (x.id === p.id ? p : x));
      return p;
    },
    duplicateProfile: async (id, name) => {
      const src = profiles.find((x) => x.id === id);
      if (!src) throw "Perfil não encontrado";
      const copy = { ...src, name, id: `${slug(name)}-${profiles.length + 1}`, pinned: false };
      profiles.push(copy);
      return copy;
    },
    deleteProfile: async (id) => {
      profiles = profiles.filter((x) => x.id !== id);
    },
    play: async (profileId) => {
      if (phase !== "idle") throw "O jogo já está abrindo ou aberto.";
      const profile = profiles.find((p) => p.id === profileId);
      if (!profile) throw "Perfil não encontrado";
      emitPhase("downloading");
      const total = 120;
      [0, 1, 2, 3].forEach((i) =>
        timers.push(
          setTimeout(
            () => {
              listeners.forEach((l) =>
                l.onProgress({
                  doneFiles: (total * (i + 1)) / 4,
                  totalFiles: total,
                  bytes: (i + 1) * 25_000_000,
                  totalBytes: 100_000_000,
                }),
              );
            },
            step * (i + 1) * 0.5,
          ),
        ),
      );
      timers.push(setTimeout(() => emitPhase("verifying"), step * 2.5));
      timers.push(setTimeout(() => emitPhase("launching"), step * 3));
      timers.push(
        setTimeout(() => {
          emitPhase("playing");
          profiles = profiles.map((p) =>
            p.id === profileId ? { ...p, lastPlayedAt: Date.now() / 1000 } : p,
          );
          listeners.forEach((l) => {
            l.onStatus?.({ state: "server", server: "play.exemplo.com", clientVersion: "0.1.0" });
            l.onLog({ level: "info", text: "Setting user: Jogador" });
            l.onLog({ level: "info", text: "LWJGL Version: 2.9.4" });
            l.onLog({ level: "warn", text: "Simulação: o jogo de verdade só abre no app." });
          });
        }, step * 3.5),
      );
      timers.push(
        setTimeout(() => {
          listeners.forEach((l) =>
            l.onExit(
              opts.crash
                ? {
                    code: 1,
                    crashed: true,
                    crashReport: "crash-reports/crash-simulado.txt",
                    error: null,
                  }
                : { code: 0, crashed: false, crashReport: null, error: null },
            ),
          );
          emitPhase("idle");
        }, step * 6),
      );
    },
    cancelPlay: async () => {
      timers.splice(0).forEach(clearTimeout);
      emitPhase("idle");
    },
    playStatus: async () => phase,
    subscribe: async (events) => {
      listeners.add(events);
      return () => listeners.delete(events);
    },
  };
}
