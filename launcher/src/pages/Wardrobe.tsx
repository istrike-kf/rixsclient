import { useEffect, useRef, useState } from "react";
import { backend, errorMessage } from "../api/backend";
import type { SkinEntry } from "../api/types";
import { Button, Card, PageHeader, Segmented } from "../components/ui";
import { useStore, useT } from "../state/store";

const CAPES = [
  "none",
  "rixs",
  "carbono",
  "brasa",
  "brasil",
  "neon",
  "rixs-animada",
  "galaxia",
  "fogo",
] as const;
const HATS = ["none", "cartola", "coroa", "bone", "aureola", "chifres"] as const;
const WINGS = ["none", "rixs", "anjo", "dragao"] as const;

/** Prévia 3D (skinview3d). Sem WebGL (testes, PCs muito antigos), a prévia some sem erro. */
function Preview({ skin, cape, slim }: { skin: string; cape: string | null; slim: boolean }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    let viewer: { dispose(): void } | null = null;
    let cancelled = false;
    void import("skinview3d")
      .then((sv) => {
        if (cancelled || !canvas.current) return;
        try {
          const v = new sv.SkinViewer({ canvas: canvas.current, width: 220, height: 300 });
          void v.loadSkin(skin, { model: slim ? "slim" : "default" });
          if (cape) void v.loadCape(cape);
          v.animation = new sv.WalkingAnimation();
          v.autoRotate = true;
          viewer = v;
        } catch {
          viewer = null;
        }
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
      viewer?.dispose();
    };
  }, [skin, cape, slim]);
  return (
    <canvas
      ref={canvas}
      width={220}
      height={300}
      aria-hidden="true"
      className="rounded-lg bg-surface-2"
    />
  );
}

function readAsBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const r = new FileReader();
    r.onload = () => resolve(String(r.result).split(",")[1] ?? "");
    r.onerror = () => reject(r.error);
    r.readAsDataURL(file);
  });
}

export function Wardrobe() {
  const t = useT();
  const settings = useStore((s) => s.settings);
  const update = useStore((s) => s.updateSettings);
  const toast = useStore((s) => s.toast);
  const [skins, setSkins] = useState<SkinEntry[]>([]);
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let alive = true;
    backend()
      .listSkins()
      .then((list) => alive && setSkins(list))
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, [version]);

  const current = skins.find((s) => s.file === settings.skin);
  const skinUrl = current?.dataUrl ?? "/cosmetics/skin-padrao.png";
  const capeUrl = settings.cape === "none" ? null : `/cosmetics/${settings.cape}.png`;

  const onFile = async (file: File | undefined) => {
    if (!file) return;
    try {
      const saved = await backend().importSkin(file.name, await readAsBase64(file));
      await update({ skin: saved });
      setVersion((v) => v + 1);
    } catch (e) {
      toast(errorMessage(e) || t("wardrobe.invalidSkin"), "error");
    }
  };

  return (
    <div className="p-8">
      <PageHeader title={t("nav.wardrobe")} />
      <div className="flex flex-wrap gap-6">
        <div className="flex flex-col items-center gap-2">
          <Preview skin={skinUrl} cape={capeUrl} slim={settings.skinModel === "slim"} />
          <span className="text-xs text-fg-muted">{t("wardrobe.preview")}</span>
        </div>
        <div className="min-w-80 flex-1 space-y-6">
          <Card>
            <h2 className="rx-display text-[13px]">{t("wardrobe.capes")}</h2>
            <p className="mb-4 text-sm text-fg-muted">{t("wardrobe.capesHint")}</p>
            <div className="flex flex-wrap gap-3">
              {CAPES.map((c) => (
                <button
                  key={c}
                  type="button"
                  aria-pressed={settings.cape === c}
                  onClick={() => void update({ cape: c })}
                  className={`rx-cut rx-cut-sm flex w-24 flex-col items-center gap-2 border p-3 text-sm ${settings.cape === c ? "border-accent bg-accent/10 [--cut-line:var(--rx-accent)]" : "border-line hover:bg-surface-2"}`}
                >
                  <span className="relative block h-20 w-[50px] overflow-hidden rounded bg-surface-3">
                    {c !== "none" && (
                      <img
                        src={`/cosmetics/${c}.png`}
                        alt=""
                        className="absolute max-w-none [image-rendering:pixelated]"
                        style={{ width: 320, height: 160, left: -5, top: -5 }}
                      />
                    )}
                  </span>
                  {t(`wardrobe.cape.${c}`)}
                </button>
              ))}
            </div>
          </Card>
          <Card>
            <h2 className="rx-display text-[13px]">{t("wardrobe.hats")}</h2>
            <p className="mb-4 text-sm text-fg-muted">{t("wardrobe.extrasHint")}</p>
            <ItemGrid
              items={HATS}
              selected={settings.hat}
              image={(h) => `/cosmetics/hat-${h}.png`}
              label={(h) => t(`wardrobe.hat.${h}`)}
              onPick={(hat) => void update({ hat })}
            />
            <h2 className="rx-display mt-6 text-[13px]">{t("wardrobe.wings")}</h2>
            <ItemGrid
              items={WINGS}
              selected={settings.wings}
              image={(w) => `/cosmetics/wings-${w}.png`}
              label={(w) => t(`wardrobe.wing.${w}`)}
              onPick={(wings) => void update({ wings })}
            />
          </Card>
          <Card>
            <h2 className="rx-display text-[13px]">{t("wardrobe.skins")}</h2>
            <p className="mb-4 text-sm text-fg-muted">{t("wardrobe.skinsHint")}</p>
            <div className="mb-4 flex flex-wrap items-center gap-3">
              <label className="rx-slant cursor-pointer bg-accent-strong py-2 font-display text-sm font-semibold uppercase tracking-[0.12em] text-on-accent hover:bg-accent">
                {t("wardrobe.import")}
                <input
                  type="file"
                  accept="image/png"
                  className="sr-only"
                  onChange={(e) => void onFile(e.target.files?.[0])}
                />
              </label>
              <Segmented
                label={t("wardrobe.model")}
                value={settings.skinModel}
                onChange={(skinModel) => void update({ skinModel })}
                options={[
                  { value: "classic", label: t("wardrobe.model.classic") },
                  { value: "slim", label: t("wardrobe.model.slim") },
                ]}
              />
            </div>
            <ul className="flex flex-wrap gap-3">
              <li>
                <Button
                  variant={settings.skin === null ? "primary" : "secondary"}
                  onClick={() => void update({ skin: null })}
                >
                  {t("wardrobe.noSkin")}
                </Button>
              </li>
              {skins.map((s) => (
                <li
                  key={s.file}
                  className="flex items-center gap-2 rounded-md border border-line p-2"
                >
                  <img
                    src={s.dataUrl}
                    alt=""
                    width={32}
                    height={32}
                    className="[image-rendering:pixelated]"
                  />
                  <span className="text-sm">{s.file.replace(/\.png$/, "")}</span>
                  <Button
                    variant={settings.skin === s.file ? "primary" : "ghost"}
                    className="!py-1"
                    onClick={() => void update({ skin: s.file })}
                  >
                    {settings.skin === s.file ? t("wardrobe.inUse") : t("wardrobe.useSkin")}
                  </Button>
                </li>
              ))}
            </ul>
          </Card>
        </div>
      </div>
    </div>
  );
}

function ItemGrid<T extends string>({
  items,
  selected,
  image,
  label,
  onPick,
}: {
  items: readonly T[];
  selected: string;
  image: (id: T) => string;
  label: (id: T) => string;
  onPick: (id: T) => void;
}) {
  return (
    <div className="flex flex-wrap gap-3">
      {items.map((id) => (
        <button
          key={id}
          type="button"
          aria-pressed={selected === id}
          onClick={() => onPick(id)}
          className={`rx-cut rx-cut-sm flex w-24 flex-col items-center gap-2 border p-3 text-sm ${selected === id ? "border-accent bg-accent/10 [--cut-line:var(--rx-accent)]" : "border-line hover:bg-surface-2"}`}
        >
          <span className="flex h-16 w-16 items-center justify-center overflow-hidden rounded bg-surface-3">
            {id !== "none" && (
              <img src={image(id)} alt="" className="h-14 w-14 [image-rendering:pixelated]" />
            )}
          </span>
          {label(id)}
        </button>
      ))}
    </div>
  );
}
