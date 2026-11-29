import { useState } from "react";
import { backend } from "../api/backend";
import { MicrosoftLogin, OfflineAccountForm } from "../components/AccountForms";
import { Button, Card, Segmented } from "../components/ui";
import { LOCALES, LOCALE_NAMES } from "../i18n";
import type { Accent, Theme } from "../api/types";
import { useStore, useT } from "../state/store";

const STEPS = 4;

/** Boas-vindas em passos, todos puláveis. A importação de outros launchers chega na Fase 10. */
export function Onboarding() {
  const t = useT();
  const settings = useStore((s) => s.settings);
  const update = useStore((s) => s.updateSettings);
  const locale = useStore((s) => s.locale);
  const system = useStore((s) => s.systemInfo);
  const accounts = useStore((s) => s.accounts);
  const profiles = useStore((s) => s.profiles);
  const refreshProfiles = useStore((s) => s.refreshProfiles);
  const [step, setStep] = useState(1);
  const [added, setAdded] = useState<string | null>(null);

  const finish = async () => {
    // Aplica a sugestão de hardware ao perfil padrão.
    const rixs = profiles.find((p) => p.kind === "rixs");
    if (rixs && system) {
      await backend().updateProfile({
        ...rixs,
        ramMaxMb: system.recommendedRamMb,
        jvmPreset: system.lowEnd ? "low-end" : "balanced",
        potatoMode: system.lowEnd,
      });
      await refreshProfiles();
    }
    await update({ onboardingCompleted: true });
  };
  const next = () => (step < STEPS ? setStep(step + 1) : void finish());

  return (
    <div className="flex h-full items-center justify-center p-8">
      <Card className="w-full max-w-xl space-y-6 !p-8">
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-fg-muted">
            {t("onboarding.step", { n: step, total: STEPS })}
          </span>
          <button
            type="button"
            className="text-sm text-fg-muted hover:text-fg"
            onClick={() => void finish()}
          >
            {t("onboarding.skip")}
          </button>
        </div>

        {step === 1 && (
          <section className="space-y-4">
            <img src="/rixs-icon.svg" alt="" width={64} height={64} className="rounded-xl" />
            <h1 className="text-3xl font-extrabold tracking-tight">{t("onboarding.welcome")}</h1>
            <p className="text-fg-muted">{t("onboarding.language")}</p>
            <div className="grid gap-2">
              {LOCALES.map((l) => (
                <button
                  key={l}
                  type="button"
                  aria-pressed={locale === l}
                  onClick={() => void update({ locale: l })}
                  className={`rounded-md border px-4 py-3 text-left font-medium ${locale === l ? "border-accent bg-surface-2" : "border-border hover:bg-surface-2"}`}
                >
                  {LOCALE_NAMES[l]}
                </button>
              ))}
            </div>
          </section>
        )}

        {step === 2 && (
          <section className="space-y-4">
            <h1 className="text-2xl font-bold">{t("onboarding.look")}</h1>
            <Segmented<Theme>
              label={t("settings.theme")}
              value={settings.theme}
              onChange={(theme) => void update({ theme })}
              options={(["dark", "light", "system"] as const).map((v) => ({
                value: v,
                label: t(`settings.theme.${v}`),
              }))}
            />
            <Segmented<Accent>
              label={t("settings.accent")}
              value={settings.accent}
              onChange={(accent) => void update({ accent })}
              options={(["rixs", "carmim", "brasa"] as const).map((v) => ({
                value: v,
                label: t(`settings.accent.${v}`),
              }))}
            />
          </section>
        )}

        {step === 3 && (
          <section className="space-y-5">
            <h1 className="text-2xl font-bold">{t("onboarding.login")}</h1>
            <div className="space-y-2">
              <h2 className="font-semibold">{t("accounts.offlineTitle")}</h2>
              <p className="text-sm text-fg-muted">{t("accounts.offlineHelp")}</p>
              <OfflineAccountForm onAdded={(a) => setAdded(a.name)} />
            </div>
            <div className="space-y-2">
              <h2 className="font-semibold">{t("accounts.microsoftTitle")}</h2>
              <MicrosoftLogin onAdded={(a) => setAdded(a.name)} />
            </div>
            {added && (
              <p role="status" className="text-sm font-medium text-success">
                {t("onboarding.offlineAdded", { name: added })}
              </p>
            )}
          </section>
        )}

        {step === 4 && (
          <section className="space-y-3">
            <h1 className="text-2xl font-bold">{t("onboarding.hardware")}</h1>
            {system && (
              <>
                <p className="text-fg-muted">
                  {system.cpuName && `${system.cpuName} · `}
                  {t("onboarding.ramInfo", {
                    ram: Math.round(system.totalRamMb / 1024),
                    cores: system.cpuCores,
                  })}
                </p>
                <p>{t("onboarding.recommend", { mb: system.recommendedRamMb })}</p>
                {system.lowEnd && <p className="text-sm text-warning">{t("onboarding.lowEnd")}</p>}
              </>
            )}
          </section>
        )}

        <div className="flex justify-between">
          <Button variant="ghost" disabled={step === 1} onClick={() => setStep(step - 1)}>
            {t("common.back")}
          </Button>
          <Button variant="primary" onClick={next}>
            {step === STEPS
              ? t("onboarding.finish")
              : step === 3 && accounts.accounts.length === 0
                ? t("onboarding.later")
                : t("onboarding.next")}
          </Button>
        </div>
      </Card>
    </div>
  );
}
