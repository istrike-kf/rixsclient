import { useStore } from "../state/store";

export function Toaster() {
  const toasts = useStore((s) => s.toasts);
  return (
    <div
      aria-live="polite"
      className="pointer-events-none fixed bottom-4 right-4 z-[60] flex w-80 flex-col gap-2"
    >
      {toasts.map((t) => (
        <div
          key={t.id}
          role={t.tone === "error" ? "alert" : "status"}
          className={`pointer-events-auto rounded-lg border bg-surface-1 px-4 py-3 text-sm shadow-[var(--rx-shadow-md)] ${
            t.tone === "error"
              ? "border-error/50"
              : t.tone === "success"
                ? "border-success/50"
                : "border-border"
          }`}
        >
          {t.text}
        </div>
      ))}
    </div>
  );
}
