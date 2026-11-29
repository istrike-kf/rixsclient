import { useEffect, useState } from "react";
import { backend, errorMessage } from "../api/backend";
import type { ProjectDetails, ProjectKind, SearchHit, SortBy } from "../api/types";
import { Icon } from "../components/Icon";
import { InstallDialog } from "../components/InstallDialog";
import {
  Button,
  EmptyState,
  ErrorState,
  Modal,
  PageHeader,
  Segmented,
  Skeleton,
  inputClass,
} from "../components/ui";
import { useStore, useT } from "../state/store";

const PAGE = 20;

function ProjectModal({
  hit,
  kind,
  onClose,
  onInstall,
}: {
  hit: SearchHit;
  kind: ProjectKind;
  onClose: () => void;
  onInstall: (versionId: string | null) => void;
}) {
  const t = useT();
  const [details, setDetails] = useState<ProjectDetails | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    backend()
      .modrinthProject(hit.project_id, kind)
      .then(setDetails)
      .catch((e) => setError(errorMessage(e)));
  }, [hit.project_id, kind]);
  const url = `https://modrinth.com/${hit.project_type}/${hit.slug}`;
  return (
    <Modal
      title={hit.title}
      onClose={onClose}
      footer={
        <>
          <Button onClick={() => void backend().openUrl(url)}>
            <Icon name="external" size={14} />
            {t("explore.viewOnModrinth")}
          </Button>
          <Button variant="primary" onClick={() => onInstall(null)}>
            {t("explore.install")}
          </Button>
        </>
      }
    >
      {error && <ErrorState message={error} />}
      {!details && !error && <Skeleton className="h-32 w-full" />}
      {details && (
        <>
          <p className="text-sm">{details.project.description}</p>
          {details.project.gallery.length > 0 && (
            <div className="flex gap-2 overflow-x-auto">
              {details.project.gallery.slice(0, 4).map((g) => (
                <img
                  key={g.url}
                  src={g.url}
                  alt={g.title ?? ""}
                  className="h-28 rounded-md object-cover"
                  loading="lazy"
                />
              ))}
            </div>
          )}
          <pre className="max-h-48 overflow-auto whitespace-pre-wrap rounded-md bg-surface-2 p-3 font-sans text-xs text-fg-muted">
            {details.project.body.slice(0, 3000)}
          </pre>
          <div>
            <p className="mb-1 text-sm font-semibold">{t("explore.versions")}</p>
            <ul className="max-h-40 space-y-1 overflow-auto">
              {details.versions.slice(0, 10).map((v) => (
                <li key={v.id} className="flex items-center justify-between text-sm">
                  <span>
                    {v.version_number}{" "}
                    <span className="text-xs text-fg-muted">{v.date_published.slice(0, 10)}</span>
                  </span>
                  <Button variant="ghost" className="!py-1" onClick={() => onInstall(v.id)}>
                    {t("explore.install")}
                  </Button>
                </li>
              ))}
            </ul>
          </div>
          {details.project.license && (
            <p className="text-xs text-fg-muted">
              {t("explore.license", {
                name: details.project.license.name || details.project.license.id,
              })}
            </p>
          )}
          <p className="text-xs text-fg-muted">{t("explore.source")}</p>
        </>
      )}
    </Modal>
  );
}

export function Explore() {
  const t = useT();
  const locale = useStore((s) => s.locale);
  const [kind, setKind] = useState<ProjectKind>("mod");
  const [query, setQuery] = useState("");
  const [sort, setSort] = useState<SortBy>("downloads");
  const [hits, setHits] = useState<SearchHit[]>([]);
  const [total, setTotal] = useState(0);
  const [loadedKey, setLoadedKey] = useState<string | null>(null);
  const [failure, setFailure] = useState<{ key: string; message: string } | null>(null);
  const [open, setOpen] = useState<SearchHit | null>(null);
  const [installing, setInstalling] = useState<{ hit: SearchHit; versionId: string | null } | null>(
    null,
  );
  const [retry, setRetry] = useState(0);

  const load = async (offset: number) => {
    const r = await backend().modrinthSearch({
      query,
      kind,
      category: null,
      sort,
      offset,
      limit: PAGE,
    });
    setTotal(r.total_hits);
    setHits((prev) => (offset === 0 ? r.hits : [...prev, ...r.hits]));
  };

  // Cada combinação de busca tem uma chave; "carregando" = a chave atual ainda não chegou.
  const key = JSON.stringify([query, kind, sort, retry]);
  const status = failure?.key === key ? "error" : loadedKey === key ? "ready" : "loading";
  const error = failure?.message ?? "";

  useEffect(() => {
    let alive = true;
    const timer = setTimeout(() => {
      load(0)
        .then(() => alive && setLoadedKey(key))
        .catch((e) => alive && setFailure({ key, message: errorMessage(e) }));
    }, 300);
    return () => {
      alive = false;
      clearTimeout(timer);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);

  const fmt = new Intl.NumberFormat(locale, { notation: "compact" });
  return (
    <div className="p-8">
      <PageHeader title={t("nav.explore")} />
      <div className="mb-5 flex flex-wrap items-center gap-3">
        <input
          className={`${inputClass} !w-auto min-w-72 flex-1`}
          placeholder={t("explore.search")}
          aria-label={t("explore.search")}
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <Segmented<ProjectKind>
          label={t("profiles.kind")}
          value={kind}
          onChange={setKind}
          options={(["mod", "resourcepack", "modpack"] as const).map((k) => ({
            value: k,
            label: t(`explore.kind.${k}`),
          }))}
        />
        <select
          aria-label={t("explore.sort")}
          className={`${inputClass} !w-44`}
          value={sort}
          onChange={(e) => setSort(e.target.value as SortBy)}
        >
          {(["relevance", "downloads", "updated", "newest"] as const).map((s) => (
            <option key={s} value={s}>
              {t(`explore.sort.${s}`)}
            </option>
          ))}
        </select>
      </div>
      {status === "error" && <ErrorState message={error} onRetry={() => setRetry((n) => n + 1)} />}
      {status === "loading" && (
        <div className="grid gap-3">
          {[0, 1, 2, 3].map((i) => (
            <Skeleton key={i} className="h-20 w-full" />
          ))}
        </div>
      )}
      {status === "ready" &&
        (hits.length === 0 ? (
          <EmptyState icon="explore" text={t("explore.empty")} />
        ) : (
          <>
            <p className="mb-3 text-sm text-fg-muted">{t("explore.results", { n: total })}</p>
            <ul className="grid grid-cols-[minmax(0,1fr)] gap-3">
              {hits.map((h) => (
                <li
                  key={h.project_id}
                  className="flex min-w-0 items-center gap-4 rounded-lg border border-border bg-surface-1 p-4 hover:border-fg-muted"
                >
                  {h.icon_url ? (
                    <img
                      src={h.icon_url}
                      alt=""
                      width={48}
                      height={48}
                      className="h-12 w-12 shrink-0 rounded-md bg-surface-3"
                      loading="lazy"
                    />
                  ) : (
                    <span className="grid h-12 w-12 shrink-0 place-items-center rounded-md bg-surface-3 text-fg-muted">
                      <Icon name="package" />
                    </span>
                  )}
                  <button
                    type="button"
                    className="min-w-0 flex-1 text-left"
                    onClick={() => setOpen(h)}
                  >
                    <span className="block truncate font-semibold">{h.title}</span>
                    <span className="block truncate text-sm text-fg-muted">{h.description}</span>
                    <span className="block text-xs text-fg-muted">
                      {t("explore.by", { author: h.author })} ·{" "}
                      {t("explore.downloads", { n: fmt.format(h.downloads) })}
                    </span>
                  </button>
                  <Button
                    variant="primary"
                    onClick={() => setInstalling({ hit: h, versionId: null })}
                  >
                    {t("explore.install")}
                  </Button>
                </li>
              ))}
            </ul>
            {hits.length < total && (
              <div className="mt-4 flex justify-center">
                <Button onClick={() => void load(hits.length)}>{t("explore.loadMore")}</Button>
              </div>
            )}
          </>
        ))}
      {open && (
        <ProjectModal
          hit={open}
          kind={kind}
          onClose={() => setOpen(null)}
          onInstall={(versionId) => {
            setInstalling({ hit: open, versionId });
            setOpen(null);
          }}
        />
      )}
      {installing && (
        <InstallDialog
          projectId={installing.hit.project_id}
          title={installing.hit.title}
          kind={kind}
          versionId={installing.versionId}
          onClose={() => setInstalling(null)}
        />
      )}
    </div>
  );
}
