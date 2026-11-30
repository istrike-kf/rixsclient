import { useState, type ReactNode } from "react";
import { AnimatePresence, motion } from "framer-motion";
import { backend } from "../api/backend";
import { MicrosoftLogin, OfflineAccountForm } from "../components/AccountForms";
import { Button, Segmented } from "../components/ui";
import { Icon } from "../components/Icon";
import { RixsMark } from "../components/Brand";
import { LOCALES, LOCALE_NAMES, type MessageKey } from "../i18n";
import type { Accent, Theme } from "../api/types";
import { useStore, useT } from "../state/store";

const STEPS = 4;
const NAV: MessageKey[] = [
  "onboarding.nav.language",
  "onboarding.nav.look",
  "onboarding.nav.account",
  "onboarding.nav.hardware",
];
/** Nos testes automáticos, sem animações. */
const ANIMATE = import.meta.env.MODE !== "test";
const EASE = [0.2, 0.8, 0.2, 1] as const;

/** Troca de passo com um corte diagonal. */
function StepWipe({ step, children }: { step: number; children: ReactNode }) {
  if (!ANIMATE) return <>{children}</>;
  return (
    <AnimatePresence mode="wait" initial={false}>
      <motion.div
        key={step}
        initial={{ clipPath: "polygon(0% 0%, 0% 0%, -30% 100%, -30% 100%)", x: -16 }}
        animate={{
          clipPath: "polygon(0% 0%, 130% 0%, 100% 100%, -30% 100%)",
          x: 0,
          transitionEnd: { clipPath: "none" },
        }}
        exit={{ opacity: 0, x: 16, transition: { duration: 0.12, ease: "easeIn" } }}
        transition={{ duration: 0.32, ease: EASE }}
      >
        {children}
      </motion.div>
    </AnimatePresence>
  );
}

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

  const title = "rx-display text-[2rem] leading-[1.1] tracking-[0.08em]";
  const ramPct = system ? Math.min(100, (system.recommendedRamMb / system.totalRamMb) * 100) : 0;

  return (
    <div className="flex h-full min-h-[36rem]">
      {/* Painel da marca */}
      <aside className="relative flex w-[38%] max-w-[420px] shrink-0 flex-col overflow-clip border-r border-line bg-ink">
        <div className="rx-stripes absolute inset-0 opacity-80" aria-hidden="true" />
        <div
          className="absolute inset-0 bg-[radial-gradient(ellipse_80%_60%_at_70%_35%,color-mix(in_srgb,var(--rx-accent-strong)_28%,transparent)_0%,transparent_70%)]"
          aria-hidden="true"
        />
        <RixsMark
          id="rx-onb-mark"
          size="110%"
          glyph="color-mix(in srgb, var(--rx-text) 4%, transparent)"
          slash="color-mix(in srgb, var(--rx-accent) 85%, transparent)"
          slashClassName="drop-shadow-[0_0_30px_var(--rx-accent)]"
          className="pointer-events-none absolute -bottom-[8%] -right-[15%] h-auto"
        />
        <motion.img
          src="/rixs-logo-stacked.svg"
          alt=""
          width={168}
          height={230}
          draggable={false}
          className="relative -ml-2 mt-10 self-center drop-shadow-[0_16px_40px_rgba(0,0,0,0.8)]"
          {...(ANIMATE
            ? {
                initial: { clipPath: "polygon(0% 0%, 0% 0%, -40% 100%, -40% 100%)" },
                animate: { clipPath: "polygon(0% 0%, 140% 0%, 100% 100%, -40% 100%)" },
                transition: { duration: 0.5, delay: 0.1, ease: EASE },
              }
            : {})}
        />
        <p className="rx-display relative mt-3 flex items-center justify-center gap-3 text-[11px] tracking-[0.5em] text-fg">
          <span className="h-[2px] w-6 bg-accent" aria-hidden="true" />
          {t("app.slogan")}
        </p>
        <ol className="relative mt-auto space-y-1 px-10 pb-10">
          {NAV.map((key, i) => {
            const n = i + 1;
            const state = n === step ? "now" : n < step ? "done" : "next";
            return (
              <li
                key={key}
                aria-current={state === "now" ? "step" : undefined}
                className={`flex items-center gap-4 py-1.5 font-display text-xs font-semibold uppercase tracking-[0.2em] transition-colors duration-200 ${
                  state === "now"
                    ? "text-fg"
                    : state === "done"
                      ? "text-fg-muted"
                      : "text-fg-muted/50"
                }`}
              >
                <span
                  className={`w-6 tabular-nums ${state === "now" ? "text-accent" : ""}`}
                  aria-hidden="true"
                >
                  {String(n).padStart(2, "0")}
                </span>
                <span
                  className={`rx-slash-mark h-4 transition-opacity duration-200 ${state === "now" ? "opacity-100" : "opacity-0"}`}
                  aria-hidden="true"
                />
                {t(key)}
                {state === "done" && <Icon name="check" size={14} className="text-accent" />}
              </li>
            );
          })}
        </ol>
      </aside>

      {/* Passos */}
      <div className="relative flex min-w-0 flex-1 flex-col px-12 py-9">
        <div className="flex items-center gap-6">
          <div className="flex gap-1.5" aria-hidden="true">
            {NAV.map((key, i) => (
              <span
                key={key}
                className={`h-1.5 w-12 transition-colors duration-300 ${i < step ? "bg-accent" : "bg-line"}`}
                style={{ clipPath: "polygon(4px 0, 100% 0, calc(100% - 4px) 100%, 0 100%)" }}
              />
            ))}
          </div>
          <span className="text-[11px] font-semibold uppercase tracking-[0.2em] text-fg-muted">
            {t("onboarding.step", { n: step, total: STEPS })}
          </span>
          <button
            type="button"
            className="ml-auto text-xs font-semibold uppercase tracking-[0.16em] text-fg-muted transition-colors hover:text-accent"
            onClick={() => void finish()}
          >
            {t("onboarding.skip")}
          </button>
        </div>

        <div className="flex flex-1 flex-col justify-center py-8">
          <div className="w-full max-w-xl">
            <StepWipe step={step}>
              {step === 1 && (
                <section className="space-y-6">
                  <h1 className={title}>{t("onboarding.welcome")}</h1>
                  <p className="text-fg-muted">{t("onboarding.language")}</p>
                  <div className="grid grid-cols-3 gap-3">
                    {LOCALES.map((l) => (
                      <button
                        key={l}
                        type="button"
                        aria-pressed={locale === l}
                        onClick={() => void update({ locale: l })}
                        className={`rx-cut flex flex-col items-start gap-6 border px-4 py-4 text-left text-sm font-medium transition-colors duration-150 ${
                          locale === l
                            ? "border-accent bg-accent/10 text-fg [--cut-line:var(--rx-accent)]"
                            : "border-line bg-surface-1/80 text-fg-muted hover:border-line-strong hover:text-fg"
                        }`}
                      >
                        <span
                          className={`rx-display text-2xl leading-none tracking-[0.1em] ${locale === l ? "text-accent" : "text-fg"}`}
                          aria-hidden="true"
                        >
                          {l.slice(0, 2)}
                        </span>
                        {LOCALE_NAMES[l]}
                      </button>
                    ))}
                  </div>
                </section>
              )}

              {step === 2 && (
                <section className="space-y-7">
                  <h1 className={title}>{t("onboarding.look")}</h1>
                  <div className="space-y-2">
                    <p className="text-[11px] font-semibold uppercase tracking-[0.16em] text-fg-muted">
                      {t("settings.theme")}
                    </p>
                    <Segmented<Theme>
                      label={t("settings.theme")}
                      value={settings.theme}
                      onChange={(theme) => void update({ theme })}
                      options={(["dark", "light", "system"] as const).map((v) => ({
                        value: v,
                        label: t(`settings.theme.${v}`),
                      }))}
                    />
                  </div>
                  <div className="space-y-2">
                    <p className="text-[11px] font-semibold uppercase tracking-[0.16em] text-fg-muted">
                      {t("settings.accent")}
                    </p>
                    <Segmented<Accent>
                      label={t("settings.accent")}
                      value={settings.accent}
                      onChange={(accent) => void update({ accent })}
                      options={(["rixs", "carmim", "brasa"] as const).map((v) => ({
                        value: v,
                        label: t(`settings.accent.${v}`),
                      }))}
                    />
                  </div>
                </section>
              )}

              {step === 3 && (
                <section className="space-y-5">
                  <h1 className={title}>{t("onboarding.login")}</h1>
                  <div className="rx-panel rx-cut space-y-2 p-5">
                    <h2 className="rx-display text-sm">{t("accounts.offlineTitle")}</h2>
                    <p className="text-sm text-fg-muted">{t("accounts.offlineHelp")}</p>
                    <OfflineAccountForm onAdded={(a) => setAdded(a.name)} />
                  </div>
                  <div className="rx-panel rx-cut space-y-3 p-5">
                    <h2 className="rx-display text-sm">{t("accounts.microsoftTitle")}</h2>
                    <MicrosoftLogin onAdded={(a) => setAdded(a.name)} />
                  </div>
                  {added && (
                    <p
                      role="status"
                      className="flex items-center gap-2 text-sm font-medium text-success"
                    >
                      <Icon name="check" size={16} />
                      {t("onboarding.offlineAdded", { name: added })}
                    </p>
                  )}
                </section>
              )}

              {step === 4 && (
                <section className="space-y-5">
                  <h1 className={title}>{t("onboarding.hardware")}</h1>
                  {system && (
                    <div className="rx-panel rx-cut space-y-4 p-5">
                      <p className="text-fg-muted">
                        {system.cpuName && `${system.cpuName} · `}
                        {t("onboarding.ramInfo", {
                          ram: Math.round(system.totalRamMb / 1024),
                          cores: system.cpuCores,
                        })}
                      </p>
                      <div aria-hidden="true">
                        <div className="flex items-end justify-between">
                          <span className="rx-display text-4xl leading-none tracking-[0.04em] text-accent">
                            {system.recommendedRamMb}
                            <span className="ml-2 text-sm text-fg-muted">MB</span>
                          </span>
                          <span className="text-xs tabular-nums text-fg-muted">
                            {Math.round(system.totalRamMb / 1024)} GB
                          </span>
                        </div>
                        <div className="mt-3 h-2 bg-line">
                          <div
                            className="h-full bg-accent"
                            style={{
                              width: `${ramPct}%`,
                              clipPath: "polygon(0 0, 100% 0, calc(100% - 6px) 100%, 0 100%)",
                            }}
                          />
                        </div>
                      </div>
                      <p>{t("onboarding.recommend", { mb: system.recommendedRamMb })}</p>
                      {system.lowEnd && (
                        <p className="text-sm text-warning">{t("onboarding.lowEnd")}</p>
                      )}
                    </div>
                  )}
                </section>
              )}
            </StepWipe>
          </div>
        </div>

        <div className="flex items-center justify-between border-t border-line pt-5">
          <Button variant="ghost" disabled={step === 1} onClick={() => setStep(step - 1)}>
            <Icon name="arrowLeft" size={16} />
            {t("common.back")}
          </Button>
          <Button variant="primary" className="h-12 min-w-52 text-sm" onClick={next}>
            {step === STEPS
              ? t("onboarding.finish")
              : step === 3 && accounts.accounts.length === 0
                ? t("onboarding.later")
                : t("onboarding.next")}
            <Icon name="arrowRight" size={16} />
          </Button>
        </div>
      </div>
    </div>
  );
}
