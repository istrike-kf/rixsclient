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
          className={`rx-cut rx-cut-sm pointer-events-auto border border-l-[3px] border-line bg-surface-1 px-4 py-3 text-sm shadow-[var(--rx-shadow-md)] ${
            t.tone === "error"
              ? "!border-l-error"
              : t.tone === "success"
                ? "!border-l-success"
                : "!border-l-accent"
          }`}
        >
          {t.text}
        </div>
      ))}
    </div>
  );
}
