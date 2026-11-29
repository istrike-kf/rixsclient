import { EmptyState, PageHeader, Card, Button } from "../components/ui";
import { useStore, useT } from "../state/store";

export function Downloads() {
  const t = useT();
  const phase = useStore((s) => s.phase);
  const progress = useStore((s) => s.progress);
  const cancel = useStore((s) => s.cancelPlay);
  const active = phase === "downloading" || phase === "verifying";
  const pct =
    progress && progress.totalBytes > 0
      ? Math.min(100, Math.round((progress.bytes / progress.totalBytes) * 100))
      : 0;
  const mb = (n: number) => (n / 1_048_576).toFixed(1);
  return (
    <div className="mx-auto max-w-3xl p-8">
      <PageHeader title={t("nav.downloads")} />
      {!active ? (
        <EmptyState icon="downloads" text={t("downloads.idle")} />
      ) : (
        <Card className="space-y-3">
          <p className="font-semibold">
            {phase === "verifying" ? t("play.verifying") : t("play.downloading", { pct })}
          </p>
          <div
            className="h-2 overflow-hidden rounded-full bg-surface-3"
            role="progressbar"
            aria-valuenow={pct}
            aria-valuemin={0}
            aria-valuemax={100}
          >
            <div className="h-full bg-accent transition-[width]" style={{ width: `${pct}%` }} />
          </div>
          {progress && (
            <p className="text-sm text-fg-muted">
              {t("downloads.files", { done: progress.doneFiles, total: progress.totalFiles })} ·{" "}
              {t("downloads.size", { done: mb(progress.bytes), total: mb(progress.totalBytes) })}
            </p>
          )}
          <Button onClick={() => void cancel()}>{t("play.cancel")}</Button>
        </Card>
      )}
    </div>
  );
}
