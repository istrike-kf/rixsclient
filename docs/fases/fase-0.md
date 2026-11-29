# Fase 0. Fundação: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-0`

## 1. Resumo simples

O projeto agora tem o "esqueleto" pronto. As três partes (núcleo em Rust, launcher e client Java) já compilam e têm testes automáticos.
O launcher abre uma janela de verdade com a logo, o slogan e o botão Jogar (ainda desligado) e conversa com o núcleo Rust.
Cores, espaçamentos e animações ficam num arquivo só, usado tanto pelo launcher quanto pelo client, com contraste conferido automaticamente.
Também já existem as traduções (pt-BR, en-US, es-ES), a lista de regras por servidor e o CI que testa tudo no Windows, macOS e Linux a cada mudança.

![Launcher na Fase 0](img/fase-0-launcher.png)

## 2. Decisões (ADRs)

- [0001 Stack](../adr/0001-stack.md): Tauri 2 + React no launcher, Rust no núcleo, Fabric/Legacy Fabric no client.
- [0002 Licença](../adr/0002-licenca.md): **proposta GPL-3.0**, aguardando sua escolha (🛑).
- [0003 Formato de config](../adr/0003-formato-de-config.md): JSON com `schemaVersion` e migrações.
- [0004 Multiversão](../adr/0004-multiversao-do-client.md): uma pasta Gradle por versão do jogo.

Ajustes em relação ao prompt (seguindo a realidade atual):
- TypeScript fixado na 6.0: o typescript-eslint ainda não suporta o TypeScript 7.
- Rust mínimo 1.92: exigido pelo Tauri 2.13.
- O Gradle usa primeiro o espelho oficial do Maven Central mantido pelo Google (o Central direto falhou várias vezes durante o desenvolvimento).

## 3. Arquivos principais

| Caminho | O que é |
| --- | --- |
| `Cargo.toml` | Workspace Rust com os 5 crates e o launcher |
| `crates/rixs-core` | Núcleo (marca, e já o começo da Fase 1: regras, JSON de versão, bibliotecas) |
| `crates/rixs-auth`, `rixs-mods`, `rixs-ipc` | Tipos iniciais de contas, loaders e IPC |
| `crates/rixs-cli` | CLI `rixs` |
| `launcher/` | App Tauri 2 + React 19 + Tailwind 4 |
| `client/` | Gradle com `common` (Java 8, sem Minecraft) e `render-api` |
| `shared/design-tokens/` | `tokens.json` + `build.mjs` (gera CSS e Java, confere contraste AA) |
| `shared/i18n/`, `shared/server-rules/`, `shared/ipc-schema/` | Traduções, regras por servidor e esquema IPC |
| `.github/workflows/ci.yml` | CI nos 3 sistemas |

## 4. Como rodar

Instale antes: Rust 1.92+ (rustup), Node 22+, pnpm 10+, JDK 21 (Temurin).
No Linux: `sudo apt install libwebkit2gtk-4.1-dev libgtk-3-dev libsoup-3.0-dev libayatana-appindicator3-dev librsvg2-dev`.
No Windows, o WebView2 já vem no Windows 10/11; instale o "Desktop development with C++" do Visual Studio Build Tools para o Rust.

```bash
cd launcher
pnpm install
pnpm tauri dev
```

## 5. Como testar

Automático (o CI roda tudo isso):

```bash
cargo test --workspace
```

```bash
cd launcher && pnpm lint && pnpm test
```

```bash
cd client && ./gradlew spotlessCheck build
```

```bash
node shared/design-tokens/build.mjs --check && node --test shared/shared.test.mjs
```

Manual: rode `pnpm tauri dev` e confira se aparece a janela com a logo, "Rixs Launcher", o slogan e o botão Jogar.

## 6. Limitações conhecidas

- O botão Jogar ainda não faz nada (Fases 1 e 3).
- O CI foi escrito mas só roda quando o projeto estiver num repositório do GitHub.
- Ainda não há instaladores (Fase 11).

## 7. Próxima fase

**Fase 1: motor do launcher (CLI).** Não começa com ponto de parada. No fim dela vou pedir para você testar a CLI no seu PC.
