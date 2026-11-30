import { useState } from "react";
import { backend, errorMessage } from "../api/backend";
import { newProfile, type JvmPreset, type Profile } from "../api/types";
import { ContentModal } from "../components/ContentModal";
import { Icon } from "../components/Icon";
import { OptiFineFlow } from "../components/OptiFineFlow";
import {
  Button,
  EmptyState,
  ErrorState,
  Field,
  Modal,
  PageHeader,
  Segmented,
  Toggle,
  inputClass,
} from "../components/ui";
import { useStore, useT } from "../state/store";

const PRESETS: JvmPreset[] = ["balanced", "low-end", "modern-zgc", "custom"];

function ProfileEditor({ initial, onClose }: { initial: Profile; onClose: () => void }) {
  const t = useT();
  const refresh = useStore((s) => s.refreshProfiles);
  const select = useStore((s) => s.selectProfile);
  const system = useStore((s) => s.systemInfo);
  const [p, setP] = useState(initial);
  const [error, setError] = useState<string | null>(null);
  const isNew = initial.id === "";
  const totalRam = system?.totalRamMb ?? 8192;
  const maxRam = Math.max(2048, Math.floor((totalRam * 0.75) / 256) * 256);
  const tooMuch = p.ramMaxMb > 6144 || (totalRam <= 8192 && p.ramMaxMb > totalRam / 2);

  const save = async () => {
    try {
      const saved = isNew ? await backend().createProfile(p) : await backend().updateProfile(p);
      await refresh();
      if (isNew) select(saved.id);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Modal
      title={isNew ? t("profiles.newTitle") : t("profiles.editTitle")}
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>{t("common.cancel")}</Button>
          <Button variant="primary" onClick={() => void save()} disabled={!p.name.trim()}>
            {t("common.save")}
          </Button>
        </>
      }
    >
      <Field label={t("profiles.name")}>
        <input
          className={inputClass}
          value={p.name}
          maxLength={40}
          onChange={(e) => setP({ ...p, name: e.target.value })}
        />
      </Field>
      <Field label={t("profiles.kind")}>
        <Segmented
          label={t("profiles.kind")}
          value={p.kind}
          onChange={(kind) =>
            setP({
              ...p,
              kind,
              icon: kind === "rixs" ? "sword" : "grass",
              loader: kind === "rixs" ? "legacy-fabric" : p.loader,
            })
          }
          options={[
            { value: "rixs", label: t("profiles.kind.rixs") },
            { value: "vanilla", label: t("profiles.kind.vanilla") },
          ]}
        />
      </Field>
      <Field label={t("profiles.version")}>
        <input className={inputClass} value="1.8.9" disabled />
      </Field>
      <Field label={t("loader.label")} hint={p.kind === "rixs" ? t("loader.rixsHint") : undefined}>
        {p.kind === "rixs" ? (
          <input className={inputClass} value={t("loader.rixs")} disabled />
        ) : (
          <Segmented
            label={t("loader.label")}
            value={p.loader}
            onChange={(loader) =>
              setP({ ...p, loader, loaderVersion: loader === p.loader ? p.loaderVersion : null })
            }
            options={(["vanilla", "legacy-fabric", "optifine"] as const).map((l) => ({
              value: l,
              label: t(`loader.${l}`),
            }))}
          />
        )}
      </Field>
      {useStore.getState().profiles.some((x) => x.id === p.id) && (
        <ImportFromMinecraft profileId={p.id} />
      )}
      {(p.kind === "rixs" || p.loader === "optifine") && (
        <OptiFineFlow
          profile={p}
          onInstalled={(updated) => {
            setP(updated);
            void refresh();
          }}
        />
      )}
      <Field
        label={t("profiles.ram", { mb: p.ramMaxMb })}
        hint={
          <>
            {t("profiles.ramHint", { mb: system?.recommendedRamMb ?? 2048 })}
            {tooMuch && <span className="mt-1 block text-warning">{t("profiles.ramTooMuch")}</span>}
          </>
        }
      >
        <input
          type="range"
          min={1024}
          max={maxRam}
          step={256}
          value={p.ramMaxMb}
          onChange={(e) => setP({ ...p, ramMaxMb: Number(e.target.value) })}
          className="w-full accent-[var(--rx-accent)]"
        />
      </Field>
      <Field label={t("profiles.preset")}>
        <select
          className={inputClass}
          value={p.jvmPreset}
          onChange={(e) => setP({ ...p, jvmPreset: e.target.value as JvmPreset })}
        >
          {PRESETS.map((preset) => (
            <option key={preset} value={preset}>
              {t(`preset.${preset}`)}
            </option>
          ))}
        </select>
      </Field>
      <Field label={t("profiles.server")}>
        <input
          className={inputClass}
          placeholder="play.exemplo.com.br"
          value={p.quickPlay ?? ""}
          onChange={(e) => setP({ ...p, quickPlay: e.target.value.trim() || null })}
        />
      </Field>
      <Field label={t("profiles.jvmArgs")}>
        <input
          className={`${inputClass} font-mono`}
          value={p.extraJvmArgs.join(" ")}
          onChange={(e) =>
            setP({ ...p, extraJvmArgs: e.target.value.split(/\s+/).filter(Boolean) })
          }
        />
      </Field>
      <Toggle
        label={t("profiles.pin")}
        checked={p.pinned}
        onChange={(pinned) => setP({ ...p, pinned })}
      />
      {error && (
        <p role="alert" className="text-sm text-error">
          {error}
        </p>
      )}
    </Modal>
  );
}

export function Profiles() {
  const t = useT();
  const profiles = useStore((s) => s.profiles);
  const selectedId = useStore((s) => s.selectedProfileId);
  const select = useStore((s) => s.selectProfile);
  const refresh = useStore((s) => s.refreshProfiles);
  const system = useStore((s) => s.systemInfo);
  const [editing, setEditing] = useState<Profile | null>(null);
  const [content, setContent] = useState<Profile | null>(null);
  const [error, setError] = useState<string | null>(null);

  const create = () =>
    setEditing(
      newProfile({
        ramMaxMb: system?.recommendedRamMb ?? 2048,
        jvmPreset: system?.lowEnd ? "low-end" : "balanced",
      }),
    );
  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      await refresh();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <div className="p-8">
      <PageHeader
        title={t("nav.profiles")}
        action={
          <Button variant="primary" onClick={create}>
            <Icon name="plus" size={16} />
            {t("profiles.new")}
          </Button>
        }
      />
      {error && <ErrorState message={error} onRetry={() => setError(null)} />}
      {profiles.length === 0 ? (
        <EmptyState
          icon="profiles"
          text={t("profiles.empty")}
          action={<Button onClick={create}>{t("profiles.new")}</Button>}
        />
      ) : (
        <ul className="grid grid-cols-[repeat(auto-fill,minmax(300px,1fr))] gap-4">
          {profiles.map((p) => (
            <li
              key={p.id}
              className={`rx-panel rx-cut rx-cut-lg group p-4 transition-colors duration-150 ${p.id === selectedId ? "!border-accent/60 bg-gradient-to-br from-accent/10 to-transparent [--cut-line:var(--rx-accent)]" : "hover:!border-line-strong"}`}
            >
              {p.id === selectedId && (
                <span className="absolute left-0 top-4 h-10 w-[3px] bg-accent" aria-hidden="true" />
              )}
              <button
                type="button"
                className="flex w-full items-center gap-3 text-left"
                onClick={() => select(p.id)}
                aria-pressed={p.id === selectedId}
              >
                <span className="rx-cut rx-cut-sm grid h-11 w-11 shrink-0 place-items-center border border-line bg-ink text-accent">
                  <Icon name={p.icon} />
                </span>
                <span className="min-w-0">
                  <span className="block truncate font-display text-[15px] font-semibold tracking-[0.02em]">
                    {p.name}
                  </span>
                  <span className="block text-[11px] uppercase tracking-[0.12em] text-fg-muted">
                    {p.kind === "rixs" ? t("profiles.kind.rixs") : "Vanilla"} · {p.minecraftVersion}{" "}
                    · {p.ramMaxMb} MB
                  </span>
                </span>
                {p.pinned && (
                  <Icon name="pin" size={14} className="ml-auto shrink-0 text-fg-muted" />
                )}
              </button>
              <div className="mt-4 flex gap-1 border-t border-line pt-3">
                <Button variant="ghost" className="!px-2" onClick={() => setContent(p)}>
                  <Icon name="package" size={14} />
                  {t("content.open")}
                </Button>
                <Button variant="ghost" className="!px-2" onClick={() => setEditing(p)}>
                  <Icon name="edit" size={14} />
                  {t("profiles.edit")}
                </Button>
                <Button
                  variant="ghost"
                  className="!px-2"
                  onClick={() =>
                    void act(() =>
                      backend().duplicateProfile(p.id, t("profiles.copyOf", { name: p.name })),
                    )
                  }
                >
                  <Icon name="copy" size={14} />
                  {t("profiles.duplicate")}
                </Button>
                <Button
                  variant="ghost"
                  className="ml-auto !px-2 hover:!text-error"
                  aria-label={`${t("common.delete")} ${p.name}`}
                  onClick={() => {
                    if (window.confirm(t("profiles.deleteConfirm", { name: p.name })))
                      void act(() => backend().deleteProfile(p.id));
                  }}
                >
                  <Icon name="trash" size={14} />
                </Button>
              </div>
            </li>
          ))}
        </ul>
      )}
      {editing && <ProfileEditor initial={editing} onClose={() => setEditing(null)} />}
      {content && <ContentModal profile={content} onClose={() => setContent(null)} />}
    </div>
  );
}

function ImportFromMinecraft({ profileId }: { profileId: string }) {
  const t = useT();
  const toast = useStore((s) => s.toast);
  const [busy, setBusy] = useState(false);
  const run = async () => {
    setBusy(true);
    try {
      const r = await backend().importMinecraft(profileId);
      toast(
        t("import.done", {
          servers: r.servers ? t("import.yes") : t("import.no"),
          options: r.options ? t("import.yes") : t("import.no"),
          packs: r.resourcePacks,
        }),
        "success",
      );
    } catch (e) {
      toast(errorMessage(e), "error");
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="rx-cut rx-cut-sm flex items-center justify-between gap-3 border border-line bg-ink/60 p-3 text-sm">
      <span className="text-fg-muted">{t("import.hint")}</span>
      <Button onClick={() => void run()} disabled={busy}>
        {t("import.button")}
      </Button>
    </div>
  );
}
