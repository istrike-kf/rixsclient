// Testes dos arquivos compartilhados. Rode com: node --test shared/shared.test.mjs
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const json = (p) => JSON.parse(readFileSync(join(here, p), "utf8"));

test("regras por servidor seguem o esquema", () => {
  const schema = json("server-rules/server-rules.schema.json");
  const rules = json("server-rules/server-rules.json");
  assert.equal(rules.schemaVersion, schema.properties.schemaVersion.const);
  assert.match(rules.updated, /^\d{4}-\d{2}-\d{2}$/);
  const hostPattern = new RegExp(schema.properties.servers.items.properties.hosts.items.pattern);
  const allowed = new Set(Object.keys(schema.properties.servers.items.properties));
  const seen = new Set();
  for (const server of rules.servers) {
    for (const key of Object.keys(server)) assert.ok(allowed.has(key), `campo desconhecido: ${key}`);
    assert.ok(server.name.trim(), "servidor sem nome");
    assert.ok(server.hosts.length > 0, `${server.name}: sem hosts`);
    for (const host of server.hosts) {
      assert.match(host, hostPattern, `${server.name}: host inválido ${host}`);
      assert.ok(!seen.has(host), `host repetido: ${host}`);
      seen.add(host);
    }
    assert.ok(Array.isArray(server.disabledModules));
  }
});

test("esquema IPC declara a versão do protocolo", () => {
  const schema = json("ipc-schema/ipc.schema.json");
  assert.equal(typeof schema["x-protocolVersion"], "number");
  assert.equal(schema.properties.v.const, schema["x-protocolVersion"]);
  for (const ref of schema.oneOf) {
    const name = ref.$ref.split("/").pop();
    assert.ok(schema.$defs[name], `mensagem ${name} não definida`);
  }
});

test("idiomas têm as mesmas chaves", () => {
  const reference = Object.keys(json("i18n/pt-BR.json")).sort();
  for (const locale of ["en-US", "es-ES"]) {
    assert.deepEqual(Object.keys(json(`i18n/${locale}.json`)).sort(), reference, locale);
  }
});

test("traduções usam os mesmos {marcadores} do pt-BR", () => {
  const marks = (text) => [...text.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).sort();
  const reference = json("i18n/pt-BR.json");
  for (const locale of ["en-US", "es-ES"]) {
    const other = json(`i18n/${locale}.json`);
    for (const [key, text] of Object.entries(reference)) {
      assert.deepEqual(marks(other[key]), marks(text), `${locale}:${key}`);
    }
  }
});
