import { useEffect, useRef, type ButtonHTMLAttributes, type ReactNode } from "react";
import { useT } from "../state/store";
import { Icon } from "./Icon";

export function Button({
  variant = "secondary",
  className = "",
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "ghost" | "danger";
}) {
  // Primário: paralelogramo carmim (o corte do "R/"). Os outros: retos, com borda fina.
  const styles = {
    primary:
      "rx-slant bg-accent-strong font-display uppercase tracking-[0.12em] text-on-accent hover:bg-accent active:translate-y-px",
    secondary:
      "rounded-sm border border-line bg-surface-2 px-4 text-fg hover:border-line-strong hover:bg-surface-3",
    ghost: "rounded-sm px-4 text-fg-muted hover:bg-surface-2 hover:text-fg",
    danger: "rounded-sm border border-line bg-surface-2 px-4 text-error hover:border-error/60",
  }[variant];
  return (
    <button
      type="button"
      className={`inline-flex items-center justify-center gap-2 py-2 text-sm font-semibold transition duration-150 ease-out disabled:cursor-not-allowed disabled:opacity-50 ${styles} ${className}`}
      {...props}
    />
  );
}

export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`rx-panel rx-cut p-5 transition-colors ${className}`}>{children}</div>;
}

export function PageHeader({ title, action }: { title: string; action?: ReactNode }) {
  return (
    <div className="mb-7 flex items-end justify-between gap-4 border-b border-line pb-4">
      <div className="flex items-center gap-4">
        <span className="rx-slash-mark h-8" aria-hidden="true" />
        <h1 className="rx-display text-2xl leading-none">{title}</h1>
      </div>
      {action}
    </div>
  );
}

export function Skeleton({ className = "" }: { className?: string }) {
  return (
    <div className={`animate-pulse rounded-sm bg-surface-2 ${className}`} aria-hidden="true" />
  );
}

export function EmptyState({
  icon,
  text,
  action,
}: {
  icon: string;
  text: string;
  action?: ReactNode;
}) {
  return (
    <div className="rx-stripes rx-cut flex flex-col items-center justify-center gap-4 border border-line p-10 text-center text-fg-muted">
      <Icon name={icon} size={40} />
      <p>{text}</p>
      {action}
    </div>
  );
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  const t = useT();
  return (
    <div role="alert" className="rx-panel rx-cut flex flex-col items-center gap-3 p-8 text-center">
      <Icon name="alert" size={36} className="text-error" />
      <p className="font-semibold">{t("state.errorTitle")}</p>
      <p className="max-w-lg text-sm text-fg-muted">{message}</p>
      {onRetry && <Button onClick={onRetry}>{t("common.retry")}</Button>}
    </div>
  );
}

export function Modal({
  title,
  onClose,
  children,
  footer,
}: {
  title: string;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
}) {
  const t = useT();
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", onKey);
    ref.current?.querySelector<HTMLElement>("input,select,button")?.focus();
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);
  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center bg-black/70 p-4"
      onMouseDown={onClose}
    >
      <div
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className="rx-cut rx-cut-lg w-full max-w-lg border border-line bg-surface-1 shadow-[var(--rx-shadow-lg)]"
        onMouseDown={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-line px-5 py-4">
          <h2 className="rx-display flex items-center gap-3 text-base">
            <span className="rx-slash-mark h-5" aria-hidden="true" />
            {title}
          </h2>
          <button
            type="button"
            aria-label={t("common.close")}
            onClick={onClose}
            className="rounded p-1 text-fg-muted hover:text-fg"
          >
            <Icon name="close" />
          </button>
        </div>
        <div className="max-h-[70vh] space-y-4 overflow-y-auto px-5 py-4">{children}</div>
        {footer && (
          <div className="flex justify-end gap-2 border-t border-line px-5 py-3">{footer}</div>
        )}
      </div>
    </div>
  );
}

export function Field({
  label,
  children,
  hint,
}: {
  label: string;
  children: ReactNode;
  hint?: ReactNode;
}) {
  return (
    <label className="block space-y-1.5">
      <span className="block text-[11px] font-semibold uppercase tracking-[0.16em] text-fg-muted">
        {label}
      </span>
      {children}
      {hint && <span className="block text-xs text-fg-muted">{hint}</span>}
    </label>
  );
}

export const inputClass =
  "w-full rounded-sm border border-line bg-ink/60 px-3 py-2 text-sm text-fg placeholder:text-fg-muted transition-colors hover:border-line-strong focus:border-accent focus:outline-none";

export function Segmented<T extends string>({
  value,
  options,
  onChange,
  label,
}: {
  value: T;
  options: { value: T; label: string }[];
  onChange: (v: T) => void;
  label: string;
}) {
  return (
    <div
      role="radiogroup"
      aria-label={label}
      className="inline-flex flex-wrap gap-1 rounded-sm border border-line bg-ink/60 p-1"
    >
      {options.map((o) => (
        <button
          key={o.value}
          type="button"
          role="radio"
          aria-checked={value === o.value}
          onClick={() => onChange(o.value)}
          className={`rx-slant !px-[calc(var(--rx-slant)+0.6rem)] py-1.5 text-sm font-semibold transition duration-150 ${
            value === o.value
              ? "bg-accent-strong text-on-accent"
              : "text-fg-muted hover:bg-surface-2 hover:text-fg"
          }`}
        >
          {o.label}
        </button>
      ))}
    </div>
  );
}

export function Toggle({
  checked,
  onChange,
  label,
}: {
  checked: boolean;
  onChange: (v: boolean) => void;
  label: string;
}) {
  return (
    <label className="flex cursor-pointer items-center justify-between gap-4">
      <span className="text-sm">{label}</span>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-label={label}
        onClick={() => onChange(!checked)}
        className={`rx-cut rx-cut-sm relative h-6 w-12 shrink-0 border transition duration-150 ${checked ? "border-accent bg-accent-strong [--cut-line:var(--rx-accent)]" : "border-line bg-ink/60"}`}
      >
        <span
          className={`absolute top-[3px] h-4 w-4 transition-all duration-150 ease-out ${checked ? "left-[27px] bg-white" : "left-[3px] bg-fg-muted"}`}
          style={{ clipPath: "polygon(4px 0, 100% 0, calc(100% - 4px) 100%, 0 100%)" }}
        />
      </button>
    </label>
  );
}
