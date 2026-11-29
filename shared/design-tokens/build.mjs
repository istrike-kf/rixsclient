// Gera os tokens de design para o launcher (CSS) e para o client (Java)
// a partir de tokens.json, e confere o contraste AA (WCAG 2.1) das cores de texto.
//
// Uso: node shared/design-tokens/build.mjs [--check]
//   --check  não escreve nada; falha se os arquivos gerados estiverem desatualizados.
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const root = join(here, "..", "..");
const tokens = JSON.parse(readFileSync(join(here, "tokens.json"), "utf8"));
const checkOnly = process.argv.includes("--check");

// ---------- contraste ----------
function luminance(hex) {
  const n = hex.replace("#", "");
  const [r, g, b] = [0, 2, 4].map((i) => parseInt(n.slice(i, i + 2), 16) / 255);
  const lin = (c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
  return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b);
}
export function contrast(a, b) {
  const [l1, l2] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (l1 + 0.05) / (l2 + 0.05);
}

const failures = [];
function need(label, fg, bg, min) {
  const c = contrast(fg, bg);
  if (c < min) failures.push(`${label}: ${fg} sobre ${bg} = ${c.toFixed(2)} (mínimo ${min})`);
}
for (const [name, t] of Object.entries(tokens.themes)) {
  for (const s of ["bg", "surface1", "surface2", "surface3"]) {
    need(`${name}.text/${s}`, t.text, t[s], 4.5);
    need(`${name}.textSecondary/${s}`, t.textSecondary, t[s], 4.5);
    for (const k of ["success", "warning", "error"]) need(`${name}.${k}/${s}`, t[k], t[s], 3);
  }
}
for (const [name, a] of Object.entries(tokens.accents)) {
  need(`accent.${name}.onStrong/strong`, a.onStrong, a.strong, 4.5);
  need(`accent.${name}.base/dark.bg`, a.base, tokens.themes.dark.bg, 3);
  need(`accent.${name}.strong/light.bg`, a.strong, tokens.themes.light.bg, 3);
}
if (failures.length) {
  console.error("Contraste insuficiente (AA):\n  " + failures.join("\n  "));
  process.exit(1);
}

// ---------- CSS (launcher) ----------
const kebab = (s) => s.replace(/[A-Z]/g, (m) => "-" + m.toLowerCase());
const header = "Gerado por shared/design-tokens/build.mjs a partir de tokens.json. Não edite à mão.";
function themeVars(t) {
  return Object.entries(t).map(([k, v]) => `  --rx-${kebab(k)}: ${v};`).join("\n");
}
const accentDefault = tokens.accents.rixs;
let css = `/* ${header} */\n:root {\n`;
css += Object.entries(tokens.space).map(([k, v]) => `  --rx-space-${k}: ${v}px;`).join("\n") + "\n";
css += Object.entries(tokens.radius).map(([k, v]) => `  --rx-radius-${k}: ${v}px;`).join("\n") + "\n";
css += Object.entries(tokens.shadow).map(([k, v]) => `  --rx-shadow-${k}: ${v};`).join("\n") + "\n";
css += Object.entries(tokens.duration).map(([k, v]) => `  --rx-duration-${k}: ${v}ms;`).join("\n") + "\n";
css += `  --rx-font-sans: "${tokens.font.sans}", ${tokens.font.fallback};\n`;
css += `  --rx-accent: ${accentDefault.base};\n  --rx-accent-strong: ${accentDefault.strong};\n  --rx-on-accent: ${accentDefault.onStrong};\n`;
css += themeVars(tokens.themes.dark) + "\n  color-scheme: dark;\n}\n\n";
css += `:root[data-theme="light"] {\n${themeVars(tokens.themes.light)}\n  color-scheme: light;\n}\n\n`;
css += `@media (prefers-color-scheme: light) {\n  :root[data-theme="system"] {\n${themeVars(tokens.themes.light).replace(/^/gm, "  ")}\n    color-scheme: light;\n  }\n}\n\n`;
for (const [name, a] of Object.entries(tokens.accents)) {
  css += `:root[data-accent="${name}"] {\n  --rx-accent: ${a.base};\n  --rx-accent-strong: ${a.strong};\n  --rx-on-accent: ${a.onStrong};\n}\n`;
}
css += `\n@media (prefers-reduced-motion: reduce) {\n  :root {\n    --rx-duration-fast: 0ms;\n    --rx-duration-base: 0ms;\n    --rx-duration-slow: 0ms;\n  }\n}\n`;

// ---------- Java (client) ----------
const argb = (hex) => "0xFF" + hex.replace("#", "").toUpperCase();
const constName = (s) => kebab(s).replace(/-/g, "_").toUpperCase();
let java = `package dev.rixsclient.common.ui;\n\n/** ${header} */\npublic final class DesignTokens {\n    private DesignTokens() {}\n\n`;
for (const [theme, t] of Object.entries(tokens.themes)) {
  java += `    /** Cores do tema ${theme} (ARGB). */\n    public static final class ${theme === "dark" ? "Dark" : "Light"} {\n        private ${theme === "dark" ? "Dark" : "Light"}() {}\n\n`;
  for (const [k, v] of Object.entries(t)) java += `        public static final int ${constName(k)} = ${argb(v)};\n`;
  java += "    }\n\n";
}
java += "    /** Cores de destaque disponíveis (ARGB). */\n    public static final class Accent {\n        private Accent() {}\n\n";
for (const [name, a] of Object.entries(tokens.accents)) {
  java += `        public static final int ${name.toUpperCase()} = ${argb(a.base)};\n        public static final int ${name.toUpperCase()}_STRONG = ${argb(a.strong)};\n`;
}
java += "    }\n\n";
java += Object.entries(tokens.radius).map(([k, v]) => `    public static final int RADIUS_${k.toUpperCase()} = ${v};`).join("\n") + "\n";
java += Object.entries(tokens.duration).map(([k, v]) => `    public static final int DURATION_${k.toUpperCase()}_MS = ${v};`).join("\n") + "\n";
java += Object.entries(tokens.space).map(([k, v]) => `    public static final int SPACE_${k} = ${v};`).join("\n") + "\n}\n";

const outputs = [
  [join(root, "launcher", "src", "styles", "tokens.css"), css],
  [join(root, "client", "common", "src", "main", "java", "dev", "rixsclient", "common", "ui", "DesignTokens.java"), java],
];
let stale = false;
for (const [path, content] of outputs) {
  if (checkOnly) {
    let current = "";
    try { current = readFileSync(path, "utf8"); } catch { /* arquivo ainda não existe */ }
    if (current !== content) { console.error(`Desatualizado: ${path}`); stale = true; }
  } else {
    mkdirSync(dirname(path), { recursive: true });
    writeFileSync(path, content);
    console.log(`Gerado: ${path.replace(root + "/", "")}`);
  }
}
if (stale) { console.error("Rode: node shared/design-tokens/build.mjs"); process.exit(1); }
console.log("Contraste AA ok em todos os pares.");
