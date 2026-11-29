import ptBR from "../../../shared/i18n/pt-BR.json";
import enUS from "../../../shared/i18n/en-US.json";
import esES from "../../../shared/i18n/es-ES.json";

export const LOCALES = ["pt-BR", "en-US", "es-ES"] as const;
export type Locale = (typeof LOCALES)[number];
export type MessageKey = keyof typeof ptBR;

const catalogs: Record<Locale, Record<MessageKey, string>> = {
  "pt-BR": ptBR,
  "en-US": enUS,
  "es-ES": esES,
};

/** Escolhe o idioma a partir do sistema; pt-BR é o padrão. */
export function detectLocale(languages: readonly string[] = navigator.languages): Locale {
  for (const lang of languages) {
    const exact = LOCALES.find((l) => l.toLowerCase() === lang.toLowerCase());
    if (exact) return exact;
    const prefix = lang.slice(0, 2).toLowerCase();
    const byPrefix = LOCALES.find((l) => l.startsWith(prefix));
    if (byPrefix) return byPrefix;
  }
  return "pt-BR";
}

export function translate(locale: Locale, key: MessageKey): string {
  return catalogs[locale][key] ?? catalogs["pt-BR"][key];
}

export function catalog(locale: Locale): Record<MessageKey, string> {
  return catalogs[locale];
}
