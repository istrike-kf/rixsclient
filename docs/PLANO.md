# Plano mestre: Rixs Client

> Este arquivo é a memória do projeto. A IA lê e atualiza ele a cada tarefa (seção 6.0 do `docs/PROMPT.md`).
> Para retomar numa conversa nova: **"Continue o Rixs Client de onde parou."**
>
> **Escopo: só Minecraft 1.8.9** (seção 0.25 do `PROMPT.md`).

## Status

| Campo | Valor |
| --- | --- |
| Modo | Manual: uma fase por vez, a pedido do dono |
| Fase atual | 7 pronta. Próximas: 8 e 11 |
| Última tarefa concluída | Fase 5 testada no jogo real (tag `fase-5`) |
| Próxima tarefa | 8. Visual (capas, skin offline, menu principal) |
| Bloqueios | Nenhum |
| Esperando o usuário | Licença (ADR 0002), testes no PC (1.13 e 3.10), client ID do Azure (2.0) |
| Atualizado em | 2026-11-29 |

Legenda: `- [ ]` a fazer · `- [x]` feito · `- [~]` adiado (ver motivo) · 🛑 ponto de parada (precisa do usuário)

---

## Fase 0. Fundação

**Objetivo:** deixar o "esqueleto" do projeto pronto, com as três partes (Rust, launcher e client Java) compilando e testadas automaticamente.

- [x] 0.1 Estrutura do monorepo (pastas da seção 1.3, `.gitignore`, `.editorconfig`, README)
- [x] 0.2 Cargo workspace com `rixs-core`, `rixs-auth`, `rixs-mods`, `rixs-ipc`, `rixs-cli` (compilando, com testes)
- [x] 0.3 Launcher Tauri 2 + React 19 + TS + Vite + Tailwind (janela "olá mundo" chamando o `rixs-core`)
- [x] 0.4 Client Gradle (Kotlin DSL) com `common` (Java 8, sem `net.minecraft`) e JUnit 5
- [x] 0.5 Tokens de design num arquivo só (`shared/design-tokens/tokens.json`) gerando CSS (launcher) e Java (client)
- [x] 0.6 `shared/`: i18n (pt-BR, en-US, es-ES), regras de servidor (JSON + schema) e esquema IPC v1
- [x] 0.7 Lint: rustfmt + clippy, ESLint + Prettier, Spotless (Java)
- [x] 0.8 CI no GitHub Actions (Windows, macOS, Linux): lint, testes e build das três partes
- [x] 0.9 ADRs iniciais: stack, licença, formato de config, multiversão do client
- [x] 0.10 Logo e paleta integradas (`assets/logo`, ícones do Tauri)
- [~] 🛑 0.11 Licença do projeto: perguntada ao usuário; seguindo com GPL-3.0 (recomendada) até a resposta

**Pronto quando:** `cargo`, `pnpm` e `gradle` compilam e testam um "olá mundo" de cada parte no CI nos 3 sistemas.
**Testes:** `cargo test --workspace`, `pnpm -C launcher test`, `./gradlew -p client test`.

## Fase 1. Motor do launcher (CLI)

**Objetivo:** abrir o Minecraft vanilla pela linha de comando, com conta offline, baixando tudo dos servidores oficiais.

- [x] 1.1 Pastas de dados por sistema (seção 2.13) e `launcher.json` com `schemaVersion`
- [x] 1.2 Manifesto de versões da Mojang com cache local
- [x] 1.3 Parser do JSON de versão: `inheritsFrom`, regras (SO, arquitetura, features), argumentos antigos e novos
- [x] 1.4 Motor de download: fila, 16 paralelos, retentativa com backoff, `.part` + rename atômico, SHA-1/SHA-256, Range
- [x] 1.5 Bibliotecas e natives (formato antigo e novo, ARM64)
- [x] 1.6 Assets (índice, objetos, `virtual`/`map_to_resources`) e `logging.client`
- [x] 1.7 Java automático: detecção local + runtimes da Mojang (`java-runtime-*`), com Adoptium de reserva
- [x] 1.8 Conta offline: validação de nick e UUID v3 igual ao vanilla
- [x] 1.9 Montagem do comando (classpath, JVM, jogo, quick play) com tokens mascarados
- [x] 1.10 Execução do processo, console com níveis e detecção básica de crash
- [x] 1.11 `rixs-cli`: `rixs versions`, `rixs install`, `rixs launch --version X --offline Nick`, `rixs verify`
- [x] 1.12 Testes: fixtures de JSON (1.7.10 a 26.x), regras por SO, teste "golden" do comando, UUID offline, downloads (hash errado, retentativa, cancelamento)
- [ ] 🛑 1.13 Teste manual no PC do usuário: abrir a 1.8.9 pela CLI

**Pronto quando:** `rixs launch --version 1.8.9 --offline Kevinho` abre o jogo vanilla. ✔ Testado neste servidor (Linux): chegou ao menu principal.

## Fase 2. Login Microsoft

- [ ] 🛑 2.0 Client ID do Azure: esperando o usuário (passo a passo em `docs/guia-azure.md`). Tudo testado com servidor falso
- [x] 2.1 OAuth 2.0 Authorization Code + PKCE com loopback
- [x] 2.2 Device Code Flow
- [x] 2.3 Xbox Live → XSTS → Minecraft → posse do jogo → perfil
- [x] 2.4 Erros XSTS traduzidos (pt-BR, en-US, es-ES)
- [x] 2.5 Cofre do SO (keyring) e renovação silenciosa
- [x] 2.6 Várias contas, `accounts.json` só com dados públicos
- [x] 2.7 Testes com servidor falso para todas as respostas

**Pronto quando:** login, logout e troca de conta funcionando, e o jogo abre em servidor premium.

## Fase 3. Launcher MVP (UI)

- [x] 3.1 Janela sem moldura, barra própria, tema escuro/claro, cor de destaque, escala
- [x] 3.2 Onboarding (5 telas puláveis)
- [x] 3.3 Início (botão JOGAR com estados), seletor de perfil
- [x] 3.4 Contas (Microsoft e offline)
- [x] 3.5 Perfis vanilla (criar, editar, duplicar, apagar com lixeira)
- [x] 3.6 Downloads, Console e Configurações básicas
- [x] 3.7 RAM automática e presets de JVM
- [x] 3.8 Estados: carregando, vazio, erro, sem internet
- [x] 3.9 Testes: Vitest (componentes) e Playwright (onboarding, login offline, criar perfil, JOGAR simulado)
- [ ] 🛑 3.10 Teste manual no PC do usuário (roteiro em `docs/fases/fase-3.md`)

## Fase 4. Loaders e conteúdo

- [x] 4.1 Legacy Fabric (1.8.9), com reserva offline
- [~] 4.2 Forge e NeoForge: fora do escopo (só 1.8.9)
- [x] 4.3 Fluxo guiado do OptiFine (🛑 falta teste com o arquivo real)
- [x] 4.4 Explorar (Modrinth v2) com filtros e página do projeto
- [x] 4.5 Dependências, conflitos, identificação por hash, `.disabled`, atualizar e reverter
- [x] 4.6 `.mrpack` · [~] CurseForge adiado (opcional; exige chave do usuário)
- [x] 4.7 Resource packs (prévia e ordem) · [~] shaders (só via OptiFine na 1.8.9) · [~] datapacks (não existem na 1.8.9)

## Fase 5. Núcleo do client

- [x] 5.1 Subprojeto `versions/1.8.9` (Legacy Fabric) com Loom
- [x] 5.2 Interfaces de adaptador (`IPlayer`, `IWorld`, `IRenderer`...) e bootstrap com isolamento de falhas
- [x] 5.3 Event bus, sistema de módulos, configurações e perfis de config
- [x] 5.4 RixsUI (primitivas, fontes MSDF, layout, componentes)
- [x] 5.5 Menu de mods (Right Shift) e editor de HUD
- [x] 5.6 Primeiros 10 módulos
- [ ] 🛑 5.7 Teste manual no PC do usuário

## Fase 6. Catálogo completo + regras + IPC
- [x] 6.1 Catálogo: 37 módulos (Chat, Scoreboard, Contorno de bloco, Hora e clima, Fogo baixo, Perspectiva, Bordas de chunk, Sua nametag, Minigames e Auto GG entraram agora; animações 1.7, minimapa, waypoints e freelook depois) · [x] 6.2 Regras por servidor · [x] 6.3 Pacotes de minigame (genérico + modelo) · [x] 6.4 IPC launcher ↔ jogo

## Fase 7. Desempenho
- [x] 7.1 Otimizações 1.8.9: FPS fora de foco, em menus e parado, limite de partículas, Entity Culling e texturas animadas desligáveis (otimização de chunks depois) · [x] 7.3 Modo Batata · [x] 7.4 `/rixsbench`

## Fase 8. Visual
- [x] 8.1 Cosméticos locais (capas, capa animada, chapéus e asas 3D) · [x] 8.2 Armário com prévia 3D · [x] 8.3 Skins locais · [x] 8.4 Menu principal próprio · [ ] 🛑 8.5 Teste manual no PC do usuário

## Fase 9. Criadores (fora do escopo por enquanto, a pedido do dono)
- [ ] 9.1 Rewind (FFmpeg) · [ ] 9.2 Clipes (cortar, 16:9 e 9:16) · [ ] 9.3 Screenshots · [ ] 9.4 Modo streamer, câmera cinemática, OBS · [ ] 🛑 9.5 Teste manual

## Fase 10. Acabamento (fora do escopo por enquanto, a pedido do dono)
- [ ] 10.1 Analisador de crash · [ ] 10.2 Importar de outros launchers · [ ] 10.3 Acessibilidade · [ ] 10.4 i18n completo · [ ] 10.5 Estados em todas as telas

## Fase 11. Lançamento 1.0
- [ ] 🛑 11.0 Chaves de assinatura (o dono gera e coloca no GitHub: `docs/lancamento.md`) · [x] 11.1 Instaladores (workflow de release) · [x] 11.2 Updater + manifesto assinado · [x] 11.3 README, Sobre, licenças, privacidade

## Fase 12. Depois do 1.0
- [ ] Replay na 1.8.9 · [~] outras versões do jogo: só se o dono pedir

---

## Bloqueios e observações

- **Fase 0:** o Maven Central direto respondeu 404 de forma intermitente neste ambiente; o Gradle usa o espelho do Google primeiro.
- **Fase 4:** a meta do Legacy Fabric respondeu 502 durante os testes; o launcher agora tenta de novo e usa a versão instalada.
- **Escopo reduzido para só 1.8.9** a pedido do dono (2026-11-29).
- **Fase 1:** neste servidor a 1.8.9 precisou do programa `xrandr` (LWJGL 2); PCs normais já têm.
- **Fase 0:** a resolução de bibliotecas (1.5) e as regras já foram adiantadas junto com o parser (1.3); falta baixar os arquivos.
