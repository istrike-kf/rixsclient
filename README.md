<p align="center">
  <img src="assets/logo/rixs-logo-horizontal-dark.svg" alt="Rixs Client" width="420">
</p>

<p align="center"><b>Entra na rixa.</b><br>Client de Minecraft: Java Edition gratuito, leve e justo, feito primeiro para jogadores brasileiros.</p>

---

> 🎮 **Minecraft 1.8.9** (Legacy Fabric). Baixe o instalador na página de [Releases](https://github.com/istrike-kf/rixsclient/releases). Progresso em [`docs/PLANO.md`](docs/PLANO.md).

## Recursos

- **Launcher:** contas Microsoft e offline, perfis, Java automático, mods e resource packs do Modrinth, OptiFine (do seu arquivo), Modo Batata para PC fraco, Armário com prévia 3D e atualização automática assinada.
- **No jogo (Right Shift):** 37 módulos (FPS, CPS, Ping, Keystrokes, armadura, poções, coordenadas, bússola, relógio, combo, alcance, velocidade, zoom, mira, ToggleSprint/Sneak, Fullbright, Chat, Scoreboard, contorno de bloco, hora e clima, perspectiva, bordas de chunk, Minigames, Auto GG e mais), editor de HUD, perfis de config, menu principal próprio, capas (com capa animada), chapéus e asas 3D, skin local, módulo Desempenho com Entity Culling e `/rixsbench`.
- **Justo:** módulos sensíveis são desligados sozinhos nos servidores que pedem (`shared/server-rules/`).

## O que é

- **Rixs Launcher:** launcher desktop leve (Windows, macOS e Linux) com contas Microsoft e offline, perfis, mods do Modrinth e Java automático.
- **Rixs Client:** mod dentro do jogo com HUD editável, otimização de FPS, cosméticos locais e ferramentas para criadores.
- **Sem cheats.** Nada que dê vantagem injusta. Respeita as regras de cada servidor.
- **Sem servidores próprios e sem telemetria.** Se o projeto parar, o launcher continua funcionando.

## Estrutura

```
crates/      núcleo em Rust (rixs-core, rixs-auth, rixs-mods, rixs-ipc, rixs-cli)
launcher/    app Tauri 2 + React
client/      mod Java (common, render-api e versions/1.8.9)
shared/      i18n, regras por servidor, esquema IPC e tokens de design
assets/      logo e ícones
docs/        PROMPT.md, PLANO.md, ADRs e relatórios de cada fase
```

## Como compilar

Pré-requisitos: [Rust](https://rustup.rs) 1.92+, [Node.js](https://nodejs.org) 22+, [pnpm](https://pnpm.io) 10+ e um JDK 21 ([Temurin](https://adoptium.net)).
No Linux, instale também as bibliotecas do Tauri:

```bash
sudo apt install libwebkit2gtk-4.1-dev libgtk-3-dev libsoup-3.0-dev libayatana-appindicator3-dev librsvg2-dev libdbus-1-dev
```

Núcleo e CLI:

```bash
cargo test --workspace
```

```bash
cargo run -p rixs-cli --bin rixs
```

Launcher (abre a janela em modo de desenvolvimento):

```bash
cd launcher && pnpm install && pnpm tauri dev
```

Client:

```bash
cd client && ./gradlew build
```

## Download oficial

O **único** lugar oficial de download é a página de [Releases](https://github.com/istrike-kf/rixsclient/releases) deste repositório. Cada release traz o `SHA256SUMS.txt`; o launcher confere a assinatura do mod e das atualizações sozinho. Desconfie de "versões premium" ou "leaks".

## Aviso legal

O Rixs Client não é um produto oficial do Minecraft. Não é aprovado nem associado à Mojang ou à Microsoft.
O nome "Rixs Client" e a logo não fazem parte da licença do código: cópias do projeto devem usar outro nome e outra logo.

Licença do código: [GPL-3.0-or-later](LICENSE) (ver [`docs/adr/0002-licenca.md`](docs/adr/0002-licenca.md)). Privacidade: [`PRIVACY.md`](PRIVACY.md). Projetos de terceiros: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). Como lançar uma versão: [`docs/lancamento.md`](docs/lancamento.md).
