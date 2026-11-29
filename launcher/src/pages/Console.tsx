import { useEffect, useMemo, useRef, useState } from "react";
import { Button, EmptyState, PageHeader, inputClass } from "../components/ui";
import { useStore, useT } from "../state/store";

const COLORS = {
  error: "text-error",
  warn: "text-warning",
  info: "text-fg",
  debug: "text-fg-muted",
  plain: "text-fg-muted",
} as const;

export function Console() {
  const t = useT();
  const logs = useStore((s) => s.logs);
  const clear = useStore((s) => s.clearLogs);
  const [query, setQuery] = useState("");
  const [copied, setCopied] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  const shown = useMemo(() => {
    const q = query.trim().toLowerCase();
    return q ? logs.filter((l) => l.text.toLowerCase().includes(q)) : logs;
  }, [logs, query]);
  useEffect(() => {
    end.current?.scrollIntoView?.({ block: "end" });
  }, [shown.length]);

  return (
    <div className="flex h-full flex-col p-8">
      <PageHeader
        title={t("nav.console")}
        action={
          <div className="flex gap-2">
            <input
              className={`${inputClass} w-64`}
              placeholder={t("console.search")}
              aria-label={t("console.search")}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
            <Button
              disabled={logs.length === 0}
              onClick={() => {
                void navigator.clipboard?.writeText(shown.map((l) => l.text).join("\n"));
                setCopied(true);
                setTimeout(() => setCopied(false), 1500);
              }}
            >
              {copied ? t("console.copied") : t("console.copy")}
            </Button>
            <Button disabled={logs.length === 0} onClick={clear}>
              {t("console.clear")}
            </Button>
          </div>
        }
      />
      {logs.length === 0 ? (
        <EmptyState icon="console" text={t("console.empty")} />
      ) : (
        <div
          role="log"
          aria-live="off"
          className="flex-1 overflow-auto rounded-lg border border-border bg-bg p-3 font-mono text-xs leading-relaxed"
        >
          {shown.map((l, i) => (
            <div key={i} className={`whitespace-pre-wrap break-all ${COLORS[l.level]}`}>
              {l.text}
            </div>
          ))}
          <div ref={end} />
        </div>
      )}
    </div>
  );
}
