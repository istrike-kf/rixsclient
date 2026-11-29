import ptBR from "../../../shared/i18n/pt-BR.json";
import enUS from "../../../shared/i18n/en-US.json";
import esES from "../../../shared/i18n/es-ES.json";

export const LOCALES = ["pt-BR", "en-US", "es-ES"] as const;
export type Locale = (typeof LOCALES)[number];
export type MessageKey = keyof typeof ptBR;
export type Vars = Record<string, string | number>;

export const LOCALE_NAMES: Record<Locale, string> = {
  "pt-BR": "Português (Brasil)",
  "en-US": "English",
  "es-ES": "Español",
};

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

/** Idioma das configurações (se válido) ou o do sistema. */
export function resolveLocale(preferred: string | null | undefined): Locale {
  return LOCALES.find((l) => l === preferred) ?? detectLocale();
}

/** Traduz trocando `{nome}` pelos valores de `vars`. */
export function translate(locale: Locale, key: MessageKey, vars: Vars = {}): string {
  const template = catalogs[locale][key] ?? catalogs["pt-BR"][key] ?? key;
  return template.replace(/\{(\w+)\}/g, (m, name: string) =>
    name in vars ? String(vars[name]) : m,
  );
}

export function catalog(locale: Locale): Record<MessageKey, string> {
  return catalogs[locale];
}
