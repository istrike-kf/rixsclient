import { useEffect, useMemo, useState } from "react";
import { backend, errorMessage } from "../api/backend";
import { effectiveLoader, type InstallPlan, type ProjectKind } from "../api/types";
import { useStore, useT } from "../state/store";
import { Button, Field, Modal, inputClass } from "./ui";

/** Escolhe o perfil, mostra o plano (com dependências e conflitos) e instala. */
export function InstallDialog({
  projectId,
  title,
  kind,
  versionId,
  onClose,
}: {
  projectId: string;
  title: string;
  kind: ProjectKind;
  versionId?: string | null;
  onClose: () => void;
}) {
  const t = useT();
  const profiles = useStore((s) => s.profiles);
  const selected = useStore((s) => s.selectedProfileId);
  const toast = useStore((s) => s.toast);
  const refreshProfiles = useStore((s) => s.refreshProfiles);
  const targets = useMemo(
    () =>
      kind === "mod" ? profiles.filter((p) => effectiveLoader(p) === "legacy-fabric") : profiles,
    [kind, profiles],
  );
  const [profileId, setProfileId] = useState(
    targets.find((p) => p.id === selected)?.id ?? targets[0]?.id ?? "",
  );
  const [plan, setPlan] = useState<InstallPlan | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (kind === "modpack" || !profileId) return;
    let alive = true;
    backend()
      .contentPlan(profileId, projectId, kind, versionId)
      .then((p) => {
        if (!alive) return;
        setPlan(p);
        setError(null);
      })
      .catch((e) => alive && setError(errorMessage(e)));
    return () => {
      alive = false;
    };
  }, [kind, profileId, projectId, versionId]);

  const install = async () => {
    setBusy(true);
    setError(null);
    try {
      if (kind === "modpack") {
        const p = await backend().modpackInstall(projectId);
        await refreshProfiles();
        toast(t("install.modpackDone", { name: p.name }), "success");
      } else if (plan) {
        const files = await backend().contentApply(profileId, plan);
        const name = profiles.find((p) => p.id === profileId)?.name ?? "";
        toast(t("install.done", { n: files.length, profile: name }), "success");
      }
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const blocked = kind !== "modpack" && (!plan || plan.conflicts.length > 0 || !profileId);
  return (
    <Modal
      title={t("install.title", { name: title })}
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>{t("common.cancel")}</Button>
          <Button variant="primary" disabled={blocked || busy} onClick={() => void install()}>
            {busy ? t("install.working") : t("install.confirm")}
          </Button>
        </>
      }
    >
      {kind === "modpack" ? (
        <p className="text-sm text-fg-muted">{t("install.modpackHint")}</p>
      ) : targets.length === 0 ? (
        <p className="text-sm text-warning">{t("install.noProfile")}</p>
      ) : (
        <>
          <Field label={t("install.profile")}>
            <select
              className={inputClass}
              value={profileId}
              onChange={(e) => setProfileId(e.target.value)}
            >
              {targets.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          </Field>
          {!plan && !error && <p className="text-sm text-fg-muted">{t("common.loading")}</p>}
          {plan && (
            <div className="space-y-2">
              <p className="text-sm font-medium">{t("install.willInstall")}</p>
              <ul className="space-y-1">
                {plan.items.map((i) => (
                  <li
                    key={i.projectId}
                    className="flex items-center justify-between rounded-md bg-surface-2 px-3 py-2 text-sm"
                  >
                    <span>
                      {i.title} <span className="text-fg-muted">{i.version.version_number}</span>
                    </span>
                    {i.reason === "dependency" && (
                      <span className="rounded bg-surface-3 px-1.5 text-[10px] font-bold uppercase text-fg-muted">
                        {t("install.dependency")}
                      </span>
                    )}
                  </li>
                ))}
              </ul>
              {plan.conflicts.length > 0 && (
                <p role="alert" className="text-sm text-error">
                  {t("install.conflicts", { names: plan.conflicts.join(", ") })}
                </p>
              )}
              {plan.optional.length > 0 && (
                <p className="text-xs text-fg-muted">
                  {t("install.optional", { names: plan.optional.join(", ") })}
                </p>
              )}
            </div>
          )}
        </>
      )}
      {error && (
        <p role="alert" className="text-sm text-error">
          {error}
        </p>
      )}
    </Modal>
  );
}
