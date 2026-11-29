import { useCallback, useEffect, useState } from "react";
import { backend, errorMessage } from "../api/backend";
import {
  effectiveLoader,
  type ContentEntry,
  type Profile,
  type ProjectKind,
  type UpdateInfo,
} from "../api/types";
import { useStore, useT } from "../state/store";
import { Icon } from "./Icon";
import { Button, EmptyState, ErrorState, Modal, Segmented, Skeleton, Toggle } from "./ui";

export function ContentModal({ profile, onClose }: { profile: Profile; onClose: () => void }) {
  const t = useT();
  const toast = useStore((s) => s.toast);
  const setPage = useStore((s) => s.setPage);
  const [kind, setKind] = useState<ProjectKind>(
    effectiveLoader(profile) === "legacy-fabric" ? "mod" : "resourcepack",
  );
  const [entries, setEntries] = useState<ContentEntry[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [updates, setUpdates] = useState<UpdateInfo[] | null>(null);
  const [busy, setBusy] = useState(false);

  const reload = useCallback(async () => {
    try {
      const list = await backend().contentList(profile.id, kind);
      setEntries(list);
      setError(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [profile.id, kind]);

  useEffect(() => {
    let alive = true;
    backend()
      .contentList(profile.id, kind)
      .then((list) => {
        if (!alive) return;
        setEntries(list);
        setError(null);
      })
      .catch((e) => alive && setError(errorMessage(e)));
    return () => {
      alive = false;
    };
  }, [profile.id, kind]);

  const switchKind = (k: ProjectKind) => {
    setKind(k);
    setEntries(null);
    setUpdates(null);
  };

  const act = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    try {
      await fn();
      await reload();
    } catch (e) {
      toast(errorMessage(e), "error");
    } finally {
      setBusy(false);
    }
  };

  const packs = entries ?? [];
  const enabledOrder = packs.filter((p) => p.enabled).map((p) => p.fileName);
  const move = (file: string, delta: number) => {
    const order = [...enabledOrder];
    const i = order.indexOf(file);
    const j = i + delta;
    if (i < 0 || j < 0 || j >= order.length) return;
    [order[i], order[j]] = [order[j]!, order[i]!];
    void act(() => backend().resourcePacksSetOrder(profile.id, order));
  };
  const togglePack = (file: string, on: boolean) => {
    const order = on ? [file, ...enabledOrder] : enabledOrder.filter((f) => f !== file);
    void act(() => backend().resourcePacksSetOrder(profile.id, order));
  };

  return (
    <Modal title={t("content.title", { name: profile.name })} onClose={onClose}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Segmented<ProjectKind>
          label={t("content.open")}
          value={kind}
          onChange={switchKind}
          options={[
            { value: "mod", label: t("explore.kind.mod") },
            { value: "resourcepack", label: t("explore.kind.resourcepack") },
          ]}
        />
        <div className="flex gap-1">
          <Button
            variant="ghost"
            disabled={busy}
            onClick={() =>
              void backend()
                .contentUpdates(profile.id, kind)
                .then(setUpdates)
                .catch((e) => toast(errorMessage(e), "error"))
            }
          >
            <Icon name="refresh" size={14} />
            {t("content.checkUpdates")}
          </Button>
          <Button
            variant="ghost"
            onClick={() => {
              onClose();
              setPage("explore");
            }}
          >
            {t("content.findMore")}
          </Button>
        </div>
      </div>
      {kind === "mod" && effectiveLoader(profile) !== "legacy-fabric" && (
        <p className="text-sm text-warning">{t("content.needsFabric")}</p>
      )}
      {updates && updates.length === 0 && (
        <p className="text-sm text-success">{t("content.noUpdates")}</p>
      )}
      {updates && updates.length > 0 && (
        <ul className="space-y-1">
          {updates.map((u) => (
            <li
              key={u.fileName}
              className="flex items-center justify-between rounded-md bg-surface-2 px-3 py-2 text-sm"
            >
              <span>
                {u.title} <span className="text-fg-muted">{u.current}</span>
              </span>
              <Button
                variant="primary"
                className="!py-1"
                disabled={busy}
                onClick={() =>
                  void act(async () => {
                    const plan = await backend().contentPlan(
                      profile.id,
                      u.latest.project_id,
                      kind,
                      u.latest.id,
                    );
                    await backend().contentApply(profile.id, plan);
                    setUpdates((list) => list?.filter((x) => x.fileName !== u.fileName) ?? null);
                  })
                }
              >
                {t("content.update", { version: u.latest.version_number })}
              </Button>
            </li>
          ))}
        </ul>
      )}
      {error && <ErrorState message={error} onRetry={() => void reload()} />}
      {!entries && !error && <Skeleton className="h-24 w-full" />}
      {entries && entries.length === 0 && (
        <EmptyState
          icon={kind === "mod" ? "package" : "grass"}
          text={t(`content.empty.${kind === "mod" ? "mod" : "resourcepack"}`)}
        />
      )}
      {kind === "resourcepack" && packs.length > 0 && (
        <p className="text-xs text-fg-muted">{t("content.packsHint")}</p>
      )}
      {entries && entries.length > 0 && (
        <ul className="divide-y divide-border rounded-lg border border-border">
          {entries.map((e) => {
            const icon = e.packIcon ?? e.iconUrl;
            const pos = enabledOrder.indexOf(e.fileName);
            return (
              <li key={e.fileName} className="flex items-center gap-3 p-3">
                {icon ? (
                  <img
                    src={icon}
                    alt=""
                    width={36}
                    height={36}
                    className="h-9 w-9 shrink-0 rounded bg-surface-3 [image-rendering:pixelated]"
                  />
                ) : (
                  <span className="grid h-9 w-9 shrink-0 place-items-center rounded bg-surface-3 text-fg-muted">
                    <Icon name="package" size={18} />
                  </span>
                )}
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-semibold">{e.title}</p>
                  <p className="truncate text-xs text-fg-muted">
                    {e.description ??
                      (e.versionNumber
                        ? `${e.versionNumber} · ${e.fileName}`
                        : `${t("content.unknown")} · ${e.fileName}`)}
                  </p>
                </div>
                {kind === "resourcepack" && e.enabled && (
                  <>
                    <button
                      type="button"
                      aria-label={t("content.moveUp")}
                      disabled={busy || pos <= 0}
                      onClick={() => move(e.fileName, -1)}
                      className="text-fg-muted hover:text-fg disabled:opacity-30"
                    >
                      <Icon name="up" size={16} />
                    </button>
                    <button
                      type="button"
                      aria-label={t("content.moveDown")}
                      disabled={busy || pos >= enabledOrder.length - 1}
                      onClick={() => move(e.fileName, 1)}
                      className="text-fg-muted hover:text-fg disabled:opacity-30"
                    >
                      <Icon name="down" size={16} />
                    </button>
                  </>
                )}
                {e.canRevert && (
                  <button
                    type="button"
                    aria-label={t("content.revert")}
                    title={t("content.revert")}
                    disabled={busy}
                    onClick={() =>
                      void act(() => backend().contentRevert(profile.id, kind, e.fileName))
                    }
                    className="text-fg-muted hover:text-fg"
                  >
                    <Icon name="undo" size={16} />
                  </button>
                )}
                <div className="shrink-0">
                  <Toggle
                    label={`${t("content.enabled")}: ${e.title}`}
                    checked={e.enabled}
                    onChange={(on) =>
                      kind === "mod"
                        ? void act(() => backend().contentSetEnabled(profile.id, e.fileName, on))
                        : togglePack(e.fileName, on)
                    }
                  />
                </div>
                <button
                  type="button"
                  aria-label={`${t("content.remove")} ${e.title}`}
                  disabled={busy}
                  onClick={() =>
                    void act(() => backend().contentRemove(profile.id, kind, e.fileName))
                  }
                  className="text-fg-muted hover:text-error"
                >
                  <Icon name="trash" size={16} />
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </Modal>
  );
}
