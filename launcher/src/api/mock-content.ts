// Parte de conteúdo do backend simulado (Explorar, mods, resource packs, OptiFine).
import type {
  ContentEntry,
  InstallPlan,
  ModrinthVersion,
  ProjectDetails,
  ProjectKind,
  SearchHit,
  SearchQuery,
  SearchResults,
  UpdateInfo,
} from "./types";

const version = (projectId: string, number: string, deps: string[] = []): ModrinthVersion => ({
  id: `${projectId}-${number}`,
  project_id: projectId,
  name: number,
  version_number: number,
  changelog: null,
  game_versions: ["1.8.9"],
  loaders: ["legacy-fabric"],
  dependencies: deps.map((d) => ({ project_id: d, version_id: null, dependency_type: "required" })),
  date_published: "2026-01-01T00:00:00Z",
  files: [
    {
      hashes: { sha1: "0" },
      url: "",
      filename: `${projectId}-${number}.jar`,
      primary: true,
      size: 1000,
    },
  ],
});

const HITS: (SearchHit & { kind: ProjectKind; deps?: string[] })[] = [
  {
    kind: "mod",
    project_id: "hud",
    slug: "hud-plus",
    title: "HUD Plus",
    description: "Um HUD simulado para testes.",
    project_type: "mod",
    icon_url: null,
    downloads: 120_000,
    categories: ["utility"],
    author: "teste",
    date_modified: "",
    deps: ["api"],
  },
  {
    kind: "mod",
    project_id: "api",
    slug: "legacy-fabric-api",
    title: "Legacy Fabric API",
    description: "Biblioteca usada por muitos mods.",
    project_type: "mod",
    icon_url: null,
    downloads: 900_000,
    categories: ["library"],
    author: "legacyfabric",
    date_modified: "",
  },
  {
    kind: "resourcepack",
    project_id: "pack",
    slug: "pvp-pack",
    title: "Pack PvP 16x",
    description: "Texturas limpas para PvP.",
    project_type: "resourcepack",
    icon_url: null,
    downloads: 50_000,
    categories: ["16x"],
    author: "teste",
    date_modified: "",
  },
  {
    kind: "modpack",
    project_id: "mp",
    slug: "pvp-leve",
    title: "PvP Leve",
    description: "Modpack leve para PvP.",
    project_type: "modpack",
    icon_url: null,
    downloads: 8_000,
    categories: [],
    author: "teste",
    date_modified: "",
  },
];

export function createMockContent() {
  const installed = new Map<string, ContentEntry[]>();
  const list = (profileId: string) => installed.get(profileId) ?? [];
  const title = (id: string) => HITS.find((h) => h.project_id === id)?.title ?? id;
  return {
    modrinthSearch: async (q: SearchQuery): Promise<SearchResults> => {
      const term = q.query.trim().toLowerCase();
      const hits = HITS.filter(
        (h) => h.kind === q.kind && (!term || h.title.toLowerCase().includes(term)),
      );
      return {
        hits: hits.slice(q.offset, q.offset + q.limit),
        offset: q.offset,
        limit: q.limit,
        total_hits: hits.length,
      };
    },
    modrinthProject: async (id: string): Promise<ProjectDetails> => {
      const h = HITS.find((x) => x.project_id === id);
      if (!h) throw "Projeto não encontrado";
      return {
        project: {
          id,
          slug: h.slug,
          title: h.title,
          description: h.description,
          body: `# ${h.title}\n\n${h.description}`,
          project_type: h.project_type,
          icon_url: null,
          downloads: h.downloads,
          gallery: [],
          license: { id: "MIT", name: "MIT" },
          source_url: null,
        },
        versions: [version(id, "2.0.0", h.deps), version(id, "1.0.0", h.deps)],
      };
    },
    contentList: async (profileId: string, kind: ProjectKind) =>
      list(profileId).filter((e) => e.kind === kind),
    contentPlan: async (
      profileId: string,
      projectId: string,
      kind: ProjectKind,
    ): Promise<InstallPlan> => {
      const h = HITS.find((x) => x.project_id === projectId);
      if (!h) throw "Projeto não encontrado";
      const have = new Set(list(profileId).map((e) => e.projectId));
      const items: InstallPlan["items"] = [
        {
          projectId,
          title: h.title,
          iconUrl: null,
          version: version(projectId, "2.0.0", h.deps),
          reason: "requested",
        },
      ];
      for (const d of h.deps ?? [])
        if (!have.has(d))
          items.push({
            projectId: d,
            title: title(d),
            iconUrl: null,
            version: version(d, "1.0.0"),
            reason: "dependency",
          });
      return { kind, items, conflicts: [], optional: [] };
    },
    contentApply: async (profileId: string, plan: InstallPlan) => {
      const current = list(profileId).filter(
        (e) => !plan.items.some((i) => i.projectId === e.projectId),
      );
      const added: ContentEntry[] = plan.items.map((i) => ({
        kind: plan.kind,
        fileName: i.version.files[0]!.filename,
        title: i.title,
        enabled: true,
        size: 1000,
        projectId: i.projectId,
        versionNumber: i.version.version_number,
        iconUrl: null,
        packIcon: null,
        description: plan.kind === "resourcepack" ? "Pack de teste" : null,
        canRevert: false,
      }));
      installed.set(profileId, [...current, ...added]);
      return added.map((a) => a.fileName);
    },
    contentSetEnabled: async (profileId: string, fileName: string, enabled: boolean) => {
      installed.set(
        profileId,
        list(profileId).map((e) => (e.fileName === fileName ? { ...e, enabled } : e)),
      );
    },
    contentRemove: async (profileId: string, _kind: ProjectKind, fileName: string) => {
      installed.set(
        profileId,
        list(profileId).filter((e) => e.fileName !== fileName),
      );
    },
    contentUpdates: async (): Promise<UpdateInfo[]> => [],
    contentRevert: async () => {
      throw "Não há versão anterior.";
    },
    resourcePacksSetOrder: async (profileId: string, order: string[]) => {
      const packs = list(profileId).filter((e) => e.kind === "resourcepack");
      const others = list(profileId).filter((e) => e.kind !== "resourcepack");
      const sorted = [...packs].sort((a, b) => {
        const ia = order.indexOf(a.fileName);
        const ib = order.indexOf(b.fileName);
        return (ia < 0 ? 999 : ia) - (ib < 0 ? 999 : ib);
      });
      installed.set(profileId, [
        ...others,
        ...sorted.map((p) => ({ ...p, enabled: order.includes(p.fileName) })),
      ]);
    },
    addDroppedFiles: async () => [],
    optifineFind: async () => [],
    importMinecraft: async () => ({ servers: true, options: true, resourcePacks: 2 }),
    openUrl: async () => {},
  };
}
