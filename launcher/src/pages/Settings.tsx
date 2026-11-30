import { useState } from "react";
import { backend, errorMessage } from "../api/backend";
import { Button, Card, Field, PageHeader, Segmented, Toggle, inputClass } from "../components/ui";
import { LOCALES, LOCALE_NAMES } from "../i18n";
import type { Accent, Settings as S, Theme } from "../api/types";
import { useStore, useT } from "../state/store";

export function Settings() {
  const t = useT();
  const settings = useStore((s) => s.settings);
  const update = useStore((s) => s.updateSettings);
  const info = useStore((s) => s.coreInfo);
  const set = (patch: Partial<S>) => void update(patch);
  return (
    <div className="mx-auto max-w-3xl space-y-6 p-8">
      <PageHeader title={t("nav.settings")} />
      <Card className="space-y-5">
        <h2 className="rx-display text-[13px]">{t("settings.general")}</h2>
        <Field label={t("settings.language")}>
          <select
            className={inputClass}
            value={settings.locale ?? ""}
            onChange={(e) => set({ locale: e.target.value || null })}
          >
            <option value="">{t("settings.languageSystem")}</option>
            {LOCALES.map((l) => (
              <option key={l} value={l}>
                {LOCALE_NAMES[l]}
              </option>
            ))}
          </select>
        </Field>
        <Field label={t("settings.theme")}>
          <Segmented<Theme>
            label={t("settings.theme")}
            value={settings.theme}
            onChange={(theme) => set({ theme })}
            options={(["dark", "light", "system"] as const).map((v) => ({
              value: v,
              label: t(`settings.theme.${v}`),
            }))}
          />
        </Field>
        <Field label={t("settings.accent")}>
          <Segmented<Accent>
            label={t("settings.accent")}
            value={settings.accent}
            onChange={(accent) => set({ accent })}
            options={(["rixs", "carmim", "brasa"] as const).map((v) => ({
              value: v,
              label: t(`settings.accent.${v}`),
            }))}
          />
        </Field>
        <Field label={t("settings.onLaunch")}>
          <select
            className={inputClass}
            value={settings.onLaunch}
            onChange={(e) => set({ onLaunch: e.target.value as S["onLaunch"] })}
          >
            {(["keep", "minimize", "close"] as const).map((v) => (
              <option key={v} value={v}>
                {t(`settings.onLaunch.${v}`)}
              </option>
            ))}
          </select>
        </Field>
        <Field label={t("settings.downloads", { n: settings.concurrentDownloads })}>
          <input
            type="range"
            min={1}
            max={64}
            value={settings.concurrentDownloads}
            onChange={(e) => set({ concurrentDownloads: Number(e.target.value) })}
            className="w-full accent-[var(--rx-accent)]"
          />
        </Field>
        <Field label={t("settings.scale", { n: settings.uiScale })}>
          <input
            type="range"
            min={80}
            max={150}
            step={10}
            value={settings.uiScale}
            onChange={(e) => set({ uiScale: Number(e.target.value) })}
            className="w-full accent-[var(--rx-accent)]"
          />
        </Field>
        <Toggle
          label={t("settings.reduceMotion")}
          checked={settings.reduceMotion}
          onChange={(reduceMotion) => set({ reduceMotion })}
        />
      </Card>
      <Card className="space-y-2 text-sm">
        <h2 className="rx-display text-[13px]">{t("settings.about")}</h2>
        <p>
          {t("app.launcher")} · {t("settings.version", { version: info?.coreVersion ?? "?" })}
        </p>
        {info && (
          <p className="break-all text-fg-muted">{t("settings.dataDir", { path: info.dataDir })}</p>
        )}
        <UpdateCheck />
        <p className="text-fg-muted">{t("settings.license")}</p>
        <p className="text-fg-muted">{t("legal.notAffiliated")}</p>
      </Card>
    </div>
  );
}

function UpdateCheck() {
  const t = useT();
  const [status, setStatus] = useState<string | null>(null);
  const [version, setVersion] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const check = async () => {
    setBusy(true);
    try {
      const u = await backend().checkUpdate();
      setVersion(u.version);
      setStatus(
        !u.enabled
          ? t("update.disabled")
          : u.version
            ? t("update.available", { version: u.version })
            : t("update.upToDate"),
      );
    } catch (e) {
      setStatus(t("update.error", { error: errorMessage(e) }));
    } finally {
      setBusy(false);
    }
  };
  const install = async () => {
    setBusy(true);
    setStatus(t("update.installing"));
    try {
      await backend().installUpdate();
    } catch (e) {
      setStatus(t("update.error", { error: errorMessage(e) }));
      setBusy(false);
    }
  };
  return (
    <div className="flex flex-wrap items-center gap-3">
      <Button onClick={() => void check()} disabled={busy}>
        {t("update.check")}
      </Button>
      {version && (
        <Button variant="primary" onClick={() => void install()} disabled={busy}>
          {t("update.install")}
        </Button>
      )}
      {status && (
        <span role="status" className="text-fg-muted">
          {status}
        </span>
      )}
    </div>
  );
}
