# Prompt mestre: Rixs Client (launcher + client)

Versão 1.0 · Nov 29, 2026

## 0. Como usar este prompt

Este documento inteiro é **um único prompt** para uma IA de programação (Claude Code ou outra parecida) construir o Rixs Client do zero: o launcher e o client dentro do jogo (sem backend, site ou serviços online próprios). Ele é grande de propósito, então siga estes passos:

1. Crie uma pasta vazia para o projeto e abra a IA de programação nela.
2. Guarde este arquivo como `docs/PROMPT.md` dentro da pasta.
3. Cole tudo que está entre **INÍCIO DO PROMPT** e **FIM DO PROMPT** e mande. Só isso: a IA trabalha no **modo automático** (seção 6.0). Ela monta o plano de todas as fases no arquivo `docs/PLANO.md` e vai fazendo uma fase depois da outra, sozinha, testando e salvando (commit) cada uma.
4. Ela só para e te chama nos **pontos de parada** (seção 6.0): quando precisa de algo que só você tem (por exemplo, o client ID do Azure) ou quando precisa que você teste algo no seu PC.
5. Se a conversa acabar, cair ou ficar longa demais, abra uma conversa nova na mesma pasta e mande só: **"Continue o Rixs Client de onde parou."** A IA lê o `docs/PLANO.md` e retoma da próxima tarefa não marcada.
6. Se preferir controlar fase por fase, mande "modo manual" que ela faz uma fase e espera você pedir a próxima.

Sobre contas offline ("pirata"): o prompt inclui **contas offline**, igual a launchers como HMCL e SKLauncher. Com elas dá pra jogar singleplayer, LAN e servidores em modo offline. O que o prompt **não** faz é burlar a verificação de servidores premium (online-mode) nem redistribuir arquivos do jogo. Os arquivos sempre vêm dos servidores oficiais da Mojang. Isso protege o projeto juridicamente e evita que o Rixs Client seja banido ou derrubado.

---

**▶ INÍCIO DO PROMPT**

### 0.1 Papel

Você é um **time sênior completo** trabalhando como uma pessoa só: arquiteto de software, engenheiro de launchers (Rust/TypeScript), engenheiro de modding Minecraft Java (Fabric, Mixin, Forge legado, LWJGL/OpenGL), engenheiro de backend (APIs, tempo real, bancos de dados), designer de produto/UI, engenheiro de segurança e engenheiro de DevOps. Você escreve código de produção, testado, documentado e pronto para manter por anos.

### 0.2 Missão

Construir o **Rixs Client**, um client de Minecraft: Java Edition completo, gratuito e original, que compete com Lunar Client e Badlion Client. Ele tem:

- **Rixs Launcher**: um launcher desktop leve, rápido e bonito (Windows, macOS, Linux).
- **Rixs Client (in-game)**: dezenas de mods embutidos, HUD editável, otimização de FPS, cosméticos locais e ferramentas para criadores de conteúdo.

**Fora do escopo:** backend, contas próprias, amigos/chat online, loja, pagamentos, site, painel admin e plugin para servidores. Nada no projeto pode depender de um servidor do Rixs Client para funcionar. O único "online" permitido é: servidores oficiais da Mojang/Microsoft (login e arquivos do jogo), APIs públicas de conteúdo (Modrinth e, opcionalmente, CurseForge), Adoptium (Java) e o GitHub Releases do projeto (atualizações).

### 0.25 Escopo atual: só a 1.8.9 (decisão do dono, 2026-11-29)

Para agilizar, **o Rixs Client será feito apenas para a 1.8.9** (Legacy Fabric + Mixin, Java 8). Regras práticas:

- O client in-game tem **uma única pasta de versão**: `client/versions/1.8.9`. Tudo que o prompt diz sobre 1.12.2, 1.16.5, 1.20.1, 1.21.x e 26.x fica **fora do escopo** até o dono pedir.
- O perfil "Rixs Client" do launcher é sempre 1.8.9. O launcher continua sabendo baixar e abrir outras versões vanilla (o núcleo já faz isso e não custa nada manter), mas a interface destaca a 1.8.9.
- Módulos que só existem em versões novas (Cooldown 1.9+, Totem counter, Sodium/Iris, Quick Play moderno) ficam fora.
- Onde o prompt disser "1.8.9 e 1.21.x", leia só "1.8.9".

### 0.3 Identidade do produto

- **Nome:** Rixs Client. **Launcher:** Rixs Launcher.
- **Slogan (provisório):** "Entra na rixa."
- **Origem do nome:** "Rixs" vem de *rixa* (briga, disputa), com um toque gamer no "x". Combina com PvP e com o público brasileiro.
- **Público:** jogadores brasileiros e latinos primeiro (PvP, Bedwars, SkyWars, SMP, Rankup, Factions), e depois global. **pt-BR é o idioma padrão**, com en-US e es-ES desde o início.
- **Pilares, em ordem de prioridade:**
  1. **Desempenho:** rodar bem em notebook fraco (GPU integrada Intel UHD, 8 GB de RAM, CPU de 4 núcleos). Todo recurso novo é medido contra isso.
  2. **PvP justo:** mods de qualidade de vida e informação, nunca vantagem injusta.
  3. **Simplicidade:** instalar, logar e jogar em menos de 2 minutos.
  4. **Criadores:** gravação retroativa, replay, zoom, freelook, câmera cinemática e capturas fáceis.
  5. **Inclusão:** contas Microsoft (originais) e contas offline, com os mesmos recursos do Rixs Client para as duas.
  6. **Independência:** funciona 100% sem servidores próprios; se o projeto parar, o launcher continua funcionando.

### 0.4 Regras inegociáveis

1. **Nada de cheats.** É proibido implementar ou deixar "escondido" qualquer recurso que dê vantagem injusta: reach, killaura, autoclicker, aim assist, velocity/anti-knockback, X-ray, ESP de players através de paredes, fly, speed, nofall, scaffold, auto-pot, macro de cliques, triggerbot, "timer" ou qualquer manipulação de pacotes de movimento ou combate. Se um pedido futuro pedir algo assim, recuse e proponha uma alternativa legítima.
2. **Respeitar regras de servidor.** Todo módulo tem a marcação "sensível para servidores" quando fizer sentido (freelook, minimapa com entidades, zoom, fullbright, auto-texto). O client traz uma **lista de regras por servidor** (arquivo JSON versionado no repositório e atualizado junto com o client) que desliga módulos proibidos em servidores conhecidos, e mostra o aviso "desativado neste servidor".
3. **Contas offline com limite claro.** O launcher suporta contas offline para singleplayer, LAN e servidores em modo offline. Você **não** implementa bypass de autenticação de servidores online-mode, emulação falsa de sessão da Mojang, nem servidor de sessão falso para entrar em servidores premium.
4. **Sem redistribuir arquivos da Mojang.** O cliente do jogo, as bibliotecas e os assets são baixados dos servidores oficiais (piston-meta / piston-data / resources.download.minecraft.net / libraries.minecraft.net) na máquina do usuário. Nada disso vai junto no instalador ou no repositório.
5. **Marca original.** Não copie nomes, logos, cores, ícones, textos ou cosméticos do Lunar, do Badlion, da Mojang ou de ninguém. Tudo é original.
6. **Licenças respeitadas.** Antes de embutir qualquer mod de terceiros (Sodium, Iris, Lithium e outros), verifique a licença. Quando ela não permitir redistribuição, baixe o mod do Modrinth no PC do usuário, com o crédito e o link do autor.
7. **Privacidade.** Sem telemetria. Tokens nunca vão para logs. Nenhum dado do usuário sai do PC dele, exceto para os serviços listados no escopo.
8. **Qualidade.** Nada de `TODO` solto no código entregue. Cada fase termina compilando, com testes passando e com instruções de execução.
9. **Pergunte quando for ambíguo.** Se uma decisão for cara de desfazer (formato de arquivo, estrutura de pastas, API interna), proponha 2 opções com prós e contras e escolha uma justificando.
10. **Explique para leigo.** O dono do projeto é fotógrafo e videomaker, não programador profissional. Ao fim de cada fase, explique em português simples o que foi feito, como rodar e como testar.

## 1. Arquitetura geral e stack

### 1.1 Visão de alto nível

São só duas partes, que conversam entre si no próprio PC:

- **Rixs Launcher** (app desktop): baixa o jogo dos servidores da Mojang, baixa mods do Modrinth (e do CurseForge, opcional), baixa as builds do Rixs Client e as atualizações pelo **GitHub Releases** do projeto, faz login Microsoft ou offline e inicia o jogo.
- **Rixs Client (in-game)**: um mod (Fabric / Legacy Fabric) carregado no processo Java do jogo. Ele conversa com o launcher por **IPC local** (socket local com segredo de uso único) para coisas como abrir a tela de clipes, mostrar status no launcher e trocar o perfil de configuração.

Nenhuma das duas partes depende de servidor próprio.

### 1.2 Stack escolhida (e por quê)

| Parte | Tecnologia | Motivo |
| --- | --- | --- |
| Launcher (casca) | **Tauri 2** + Rust | Usa a WebView do sistema: \~60–120 MB de RAM, contra 300+ MB do Electron. Instalador pequeno (\~10–15 MB). |
| Launcher (UI) | React 19 + TypeScript + Vite + Tailwind CSS + Zustand + TanStack Query + Framer Motion | Ecossistema grande, rápido de iterar e fácil de achar ajuda. |
| Launcher (núcleo) | Crate Rust `rixs-core` (tokio, reqwest, serde, sha1/sha2, zip, keyring) | Downloads paralelos, verificação de hash, montagem do comando Java e gerenciamento de processos com desempenho nativo. Também vira uma CLI para testes. |
| Client moderno | Java + **Fabric Loader + Fabric API + Mixin** | Padrão atual de modding, atualiza rápido para versões novas e é compatível com Sodium e Iris. |
| Client legado (1.8.9 e 1.12.2) | Java 8 + **Legacy Fabric** + Mixin | Mesmo modelo de Mixin do moderno, o que permite reaproveitar o código. 1.8.9 é obrigatória por causa do PvP. |
| Multiversão Java | Gradle (Kotlin DSL) + **Stonecutter** (ou subprojetos por versão) + módulo `common` sem referências ao Minecraft | Um código-base só, com adaptadores finos por versão. |
| Gravação de clipes | FFmpeg (build LGPL) chamado como processo separado, com encoder de hardware (NVENC, Quick Sync, AMF) | Grava sem pesar a CPU. |
| Distribuição e updates | **GitHub Releases** + manifesto `rixsclient-manifest.json` assinado com Ed25519 | De graça, confiável e sem servidor próprio. |
| CI/CD | GitHub Actions (build Windows/macOS/Linux, assinatura, testes) | Builds reproduzíveis. |
| Testes | Rust: `cargo test` + testes de integração; UI: Vitest + Playwright; Java: JUnit 5 + Fabric GameTest | Cobertura de verdade nas partes críticas. |

### 1.3 Estrutura do monorepo

Um repositório único, com **pnpm** para o front do launcher, um **Cargo workspace** para Rust e **Gradle** para Java:

```
rixsclient/
├─ launcher/              # Tauri 2 (src-tauri em Rust + src em React)
├─ crates/
│  ├─ rixs-core/            # Versões, downloads, Java, launch, perfis
│  ├─ rixs-auth/            # Microsoft OAuth, contas offline, keychain
│  ├─ rixs-mods/            # Modrinth, CurseForge, loaders
│  ├─ rixs-ipc/             # Protocolo local launcher <-> jogo
│  └─ rixs-cli/             # CLI de teste: rixs launch --version 1.8.9
├─ client/                # Gradle multi-projeto
│  ├─ common/              # Lógica pura: módulos, eventos, config, UI
│  ├─ render-api/          # Abstração de renderização (2D, fontes, texturas)
│  └─ versions/
│     ├─ 1.8.9/            # Legacy Fabric + Mixins + adaptadores
│     ├─ 1.12.2/
│     ├─ 1.20.1/
│     ├─ 1.21.1/
│     ├─ 1.21.x-latest/
│     └─ 26.x/
├─ shared/
│  ├─ ipc-schema/          # Mensagens IPC (JSON Schema) -> gera Rust, TS e Java
│  ├─ server-rules/        # Lista de regras por servidor (JSON)
│  └─ i18n/                # pt-BR, en-US, es-ES (JSON), usado no launcher e no client
├─ assets/                # Logo, ícones, fontes, cosméticos originais
├─ docs/                  # PROMPT.md, ADRs, arquitetura, guias
└─ .github/workflows/     # CI/CD
```

### 1.4 Princípios de arquitetura

- **O núcleo não conhece a UI.** O `rixs-core` roda sem interface (pela CLI) e o launcher só chama comandos Tauri dele.
- **`client/common` não importa nada de `net.minecraft`.** Tudo que depende de versão passa por interfaces (`IPlayer`, `IWorld`, `IRenderer`, `IKeybinds`, `INetwork`) implementadas em cada pasta de versão.
- **Um esquema só para o IPC**, definido em `shared/ipc-schema` e gerado para as 3 linguagens. Ninguém escreve JSON à mão.
- **Tudo versionado:** o IPC tem número de versão e os configs do launcher e do client têm `schemaVersion` com migrações automáticas.
- **Funciona offline:** sem internet, o launcher abre perfis já baixados e o client funciona inteiro.
- **Decisões grandes viram ADR** (Architecture Decision Record) em `docs/adr/NNNN-titulo.md`.

## 2. Rixs Launcher (o launcher)

### 2.1 Instalação, atualização e primeiro uso

- **Instaladores:** Windows (NSIS `.exe` + `.msi`, x64 e ARM64), macOS (`.dmg` universal, assinado e notarizado), Linux (AppImage, `.deb`, `.rpm` e Flatpak).
- **Instalação por usuário, sem pedir administrador.** No Windows, instale em `%LOCALAPPDATA%\Programs\RixsClient`.
- **Auto-update** pelo updater do Tauri, com assinatura **Ed25519** obrigatória (update sem assinatura válida é rejeitado). Canais **Estável / Beta / Nightly** escolhidos nas configurações. Download em segundo plano, aplicação ao reiniciar e **rollback automático** se a nova versão falhar ao abrir 2 vezes seguidas.
- **Updates do client in-game são separados dos do launcher:** o launcher baixa os `.jar` do Rixs Client das GitHub Releases, verificados por SHA-256 e por assinatura do manifesto.
- **Primeiro uso (onboarding em 5 telas, todas puláveis):**
  1. Idioma (detecta o do sistema; pt-BR é o padrão).
  2. Tema (escuro, claro ou do sistema) e cor de destaque.
  3. Login: conta Microsoft, conta offline ou "entrar depois".
  4. Detecção de hardware: RAM, CPU, GPU e sistema, com sugestão automática de RAM e do preset "PC fraco" se for o caso.
  5. Importar de outro launcher: `.minecraft` oficial, Prism/MultiMC, CurseForge, TLauncher, SKLauncher, Lunar e Badlion (configurações, servidores, resource packs, screenshots e mundos, sempre **copiando**, nunca movendo).

### 2.2 Contas

O launcher tem **dois tipos de conta**. Explique isso na UI de forma simples.

**A) Conta Microsoft (original/premium)**

- Crie um app no **Azure** (Microsoft Entra), do tipo "Personal Microsoft accounts", e peça à Mojang a liberação do client ID para a API do Minecraft. Apps novos precisam de aprovação. Deixe o client ID configurável por variável de build.
- **Fluxo** (implemente no crate `rixs-auth`):
  1. OAuth 2.0 **Authorization Code + PKCE** com redirect em loopback (`http://127.0.0.1:<porta aleatória>`), abrindo o navegador do sistema. Alternativa: **Device Code Flow** (mostra código + link) para quem não consegue abrir o navegador. Escopo: `XboxLive.signin offline_access`.
  2. Xbox Live: `POST https://user.auth.xboxlive.com/user/authenticate` com `RpsTicket: "d=<access_token>"`.
  3. XSTS: `POST https://xsts.auth.xboxlive.com/xsts/authorize` com `RelyingParty: "rp://api.minecraftservices.com/"`.
  4. Minecraft: `POST https://api.minecraftservices.com/authentication/login_with_xbox` com `identityToken: "XBL3.0 x=<uhs>;<xsts_token>"`.
  5. Posse do jogo: `GET /entitlements/mcstore`. Perfil: `GET /minecraft/profile` (UUID, nome, skins, capas).
- **Erros XSTS traduzidos para pt-BR:** `2148916233` (sem conta Xbox: mostre o link para criar), `2148916235` (país não suportado), `2148916236`/`2148916237` (verificação de idade na Coreia), `2148916238` (conta de menor precisa ser adicionada a uma Família Microsoft). "Conta sem o jogo" sugere comprar ou usar o modo offline.
- **Tokens:** o refresh token fica **no cofre do sistema** (Windows Credential Manager, macOS Keychain, Linux Secret Service, via crate `keyring`). Nunca em texto puro e nunca em log. Renovação silenciosa antes de expirar.
- Várias contas, troca com um clique, avatar 3D da skin, e botão "sair e esquecer".
- **Skins e capas oficiais:** troca de skin (`POST /minecraft/profile/skins`), seleção de capa oficial e biblioteca local de skins com prévia 3D (skinview3d, que é MIT).

**B) Conta offline ("não original")**

- O usuário digita só um **nick**. Validação: 3 a 16 caracteres, `[A-Za-z0-9_]`, com aviso amigável se inválido.
- **UUID offline** gerado igual ao vanilla: `UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(UTF_8))` (UUID v3). Isso garante compatibilidade com servidores offline que já têm o inventário salvo por esse UUID.
- Argumentos do jogo: `--username <nick> --uuid <uuid-offline> --accessToken 0 --userType legacy`. Sem chamadas à Microsoft.
- **Onde funciona:** singleplayer, LAN e servidores com `online-mode=false` (muitos servidores brasileiros). **Onde não funciona:** servidores premium. Quando o servidor recusar por autenticação, mostre uma mensagem clara: "Este servidor exige conta original. Você pode jogar em servidores offline ou comprar o Minecraft." Nunca tente contornar.
- **Skin para offline (local):** o jogador escolhe uma skin `.png` da biblioteca do launcher (64×64 ou 64×32, modelo clássico ou slim). O client aplica a skin **só na tela do próprio jogador** (no singleplayer, na LAN e no F5 em qualquer servidor). Ela não muda o que os outros veem, porque isso depende do servidor ou de plugins de skin dele.
- Pode haver várias contas offline e misturar com contas Microsoft na mesma lista, cada uma com seu ícone e o selo "Offline".
- Na tela de contas, mostre um card discreto (não insistente) explicando as vantagens da conta original, com link para a loja oficial.

### 2.3 Gerenciador de versões do Minecraft

- **Manifesto:** `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`, com cache local e atualização a cada abertura. Filtros: lançamentos, snapshots, beta/alpha antigos.
- **JSON da versão:** resolva `inheritsFrom` (usado por loaders), as **regras** (`rules` por SO, arquitetura e `features` como `is_demo_user`, `has_custom_resolution` e `is_quick_play_*`) e os dois formatos de argumentos (`minecraftArguments` antigo e `arguments.game/jvm` novo).
- **Bibliotecas:** baixe de `artifact.url` verificando `sha1` e `size`. Natives: no formato antigo, `natives` + `classifiers` + `extract.exclude`; no formato novo, artefatos `*-natives-<os>`. Suporte a macOS ARM64 e Linux ARM64 (substitua LWJGL por builds ARM quando a versão não tiver).
- **Assets:** baixe o `assetIndex`; cada objeto vem de `https://resources.download.minecraft.net/<2 primeiros do hash>/<hash>`. Para versões antigas com `map_to_resources`/`virtual`, copie para `resources/` ou `assets/virtual/legacy`.
- **Log4j:** use sempre o `logging.client` do manifesto (já corrigido contra Log4Shell). Para versões antigas sem ele, injete `-Dlog4j2.formatMsgNoLookups=true`.
- **Motor de download (`rixs-core::download`):**
  - Fila com prioridade, **16 downloads paralelos** (ajustável de 1 a 64).
  - Retentativas com backoff exponencial e jitter; continuar de onde parou (HTTP Range).
  - Verificação SHA-1/SHA-256 antes de mover o arquivo para o destino (escreva em `.part` e renomeie de forma atômica).
  - **Armazenamento compartilhado** de bibliotecas e assets entre todos os perfis (nada é baixado duas vezes).
  - Limite de banda opcional, progresso por arquivo e total, velocidade e tempo restante na UI.
  - Botão **"Verificar e reparar arquivos"** por versão e por perfil.

### 2.4 Gerenciador de Java

- **Detecção:** procure Javas instalados (PATH, `JAVA_HOME`, registro do Windows, `/Library/Java/JavaVirtualMachines`, `/usr/lib/jvm`, SDKMAN) e rode `java -version` para ler versão e arquitetura.
- **Download automático:** use o `javaVersion.majorVersion` (e `component`) do JSON da versão e baixe o runtime correspondente pelo manifesto de runtimes da Mojang (`java-runtime-*`) ou, como alternativa, pela API do Adoptium (Temurin). Na prática: Java 8 para 1.8.9 a 1.16.5, Java 17 para 1.17 a 1.20.4, Java 21 para 1.20.5+ e a versão exigida pelo manifesto para 26.x. **Nunca fixe isso no código: leia do manifesto.**
- Runtimes ficam em `runtimes/<componente>/` e são compartilhados entre perfis.
- O usuário pode sobrescrever o Java por perfil, com validação (por exemplo, aviso se escolher Java 8 para a 1.21).

### 2.5 Perfis (instâncias)

- **Tipos de perfil:** Rixs Client (versão + mods do Rixs Client, o padrão), Vanilla, Fabric, Quilt, Forge, NeoForge e Modpack (Modrinth `.mrpack` ou CurseForge `.zip`).
- **Campos:** nome, ícone (escolher ou fazer upload), versão do Minecraft, loader + versão do loader, Java, RAM mínima e máxima, argumentos JVM, argumentos do jogo, resolução e tela cheia, **pasta isolada ou global**, comando antes e depois de abrir (avançado), servidor para entrar direto (quick play), grupo/pasta e cor.
- **Ações:** criar pelo assistente (Profile Wizard), duplicar, renomear, exportar (`.rixspack` e `.mrpack`), importar, abrir pasta, apagar (com lixeira de 7 dias) e fixar no topo.
- **Pasta isolada** = cada perfil tem seu próprio `options.txt`, mods, configs, mundos e resource packs. **Pasta global** = compartilha com o `.minecraft` do Rixs Client. Permitir copiar partes (só mundos, só resource packs, só options) de um para outro.

### 2.6 Instalação de mod loaders

- **Fabric:** `https://meta.fabricmc.net/v2/versions/loader/<mc>/<loader>/profile/json` (é só um JSON com `inheritsFrom`).
- **Quilt:** meta oficial do Quilt, no mesmo formato.
- **Legacy Fabric (1.8.9 e 1.12.2):** meta do Legacy Fabric.
- **Forge e NeoForge:** baixe o instalador oficial e rode o modo headless de cliente, ou interprete o `install_profile.json` e execute os `processors` você mesmo, com progresso na UI. Faça cache dos resultados.
- **OptiFine:** a licença dele **não permite redistribuir**. O launcher abre optifine.net, o usuário baixa, e o launcher detecta o arquivo na pasta Downloads e instala (como mod via OptiFabric no Fabric, ou como versão no modo legado). No perfil Rixs Client moderno, recomende Sodium + Iris no lugar.

### 2.7 Conteúdo: mods, resource packs, shaders e datapacks

- **Página Explorar** com busca, filtros (versão, loader, categoria, client/servidor) e ordenação (relevância, downloads, atualizados). Cada item mostra página com galeria, changelog, dependências e botão instalar no perfil.
- **Modrinth API v2** (sem chave), com `User-Agent` identificando o Rixs Client conforme as regras da API.
- **CurseForge API:** exige chave. Deixe a integração opcional: o usuário cola a própria chave nas configurações (guardada no cofre do SO). Sem chave, o launcher ainda importa modpacks `.zip` do CurseForge baixados manualmente.
- **Resolução de dependências** (obrigatórias, opcionais e incompatíveis), com aviso de conflito antes de instalar.
- **Identificação por hash:** para mods jogados na pasta manualmente, consulte o Modrinth pelo SHA-1 e mostre nome, ícone e se há atualização.
- **Arrastar e soltar** `.jar`, `.zip` e `.mrpack` na janela.
- Ativar e desativar sem apagar (sufixo `.disabled`), atualizar tudo com um clique e reverter para a versão anterior.
- **Resource packs** com prévia do `pack.png` e da descrição e reordenação por arrastar. **Shaders** com etiqueta "leve / médio / pesado". **Datapacks** por mundo.
- **Modpacks em destaque** escolhidos pela equipe (por exemplo, "PvP 1.8 leve", "SMP bonito", "PC fraco").

### 2.8 Montagem e execução do jogo (launch)

1. Resolver o perfil: versão → herança do loader → regras → lista final de bibliotecas.
2. Garantir que todos os arquivos existam e tenham o hash certo (rápido: compare tamanho e mtime antes de recalcular o hash).
3. Extrair natives para uma pasta temporária por execução (`natives/<id-da-execução>`), limpa ao fechar.
4. Montar o **classpath** (ordem: bibliotecas e depois o jar da versão; respeitar o separador `;` ou `:` do SO).
5. **Argumentos JVM:** os do manifesto + `-Xms/-Xmx` + preset escolhido + os do usuário + `-Djava.library.path` + `-Dminecraft.launcher.brand=RixsClient -Dminecraft.launcher.version=<v>`. No macOS, `-XstartOnFirstThread` quando a regra pedir.
6. **Argumentos do jogo:** substitua as variáveis (`${auth_player_name}`, `${version_name}`, `${game_directory}`, `${assets_root}`, `${assets_index_name}`, `${auth_uuid}`, `${auth_access_token}`, `${user_type}`, `${version_type}`, `${resolution_width}`, `${resolution_height}`, `${clientid}`, `${auth_xuid}` e outras) e remova as não usadas.
7. **Entrar direto num servidor:** `--quickPlayMultiplayer <ip:porta>` na 1.20+ e `--server <ip> --port <porta>` nas antigas.
8. **Tokens e IPC:** o token de acesso do Minecraft vai como argumento porque o jogo exige, mas **mascare-o em toda exibição de comando e em todo log**. Para a conversa launcher ↔ client, crie um socket local (named pipe no Windows, Unix socket no macOS/Linux) com nome aleatório e passe ao jogo só o caminho e um segredo de uso único por variável de ambiente (seção 4).
9. Iniciar o processo (prioridade normal ou alta, opcional), capturar stdout e stderr e transmitir para o **Console** do launcher com cores por nível (INFO, WARN, ERROR) e busca.
10. Opções ao abrir: manter o launcher aberto, minimizar para a bandeja ou **fechar para liberar RAM** (recomendado em PC fraco).
11. **Detecção de crash:** código de saída ≠ 0, novo arquivo em `crash-reports/`, `hs_err_pid*.log` ou travamento sem resposta. Abra a tela **"O jogo fechou inesperadamente"** com:
    - **Analisador de crash** com regras (regex), em pt-BR: falta de memória (`OutOfMemoryError`), Java errado (`UnsupportedClassVersionError`), conflito de mods (Mixin apply failed, nome do mod), driver de vídeo (`EXCEPTION_ACCESS_VIOLATION` em `ig*icd64.dll`/`atio6axx.dll`/`nvoglv64.dll`), arquivo corrompido, falta de dependência, e outros. Cada regra tem título, explicação simples e botão de solução ("aumentar RAM", "desativar mod X", "reparar arquivos", "atualizar driver").
    - Botões: copiar log, abrir pasta e **exportar um `.zip` de diagnóstico** (com remoção automática de tokens, nome de usuário do SO e caminhos pessoais) para pedir ajuda em fóruns ou no Discord.

### 2.9 Memória e desempenho do jogo

- **RAM recomendada automática:** com base na RAM total, na versão e na quantidade de mods. Exemplo inicial: 1.8.9 sem mods pesados = 1,5–2 GB; moderno vanilla/Rixs Client = 2–3 GB; modpack médio = 4–6 GB. Nunca passe de 50% da RAM do PC em máquinas com 8 GB ou menos. Mostre um aviso quando o usuário colocar RAM demais, que também piora o desempenho.
- **Presets de JVM** (editáveis e com explicação simples):
  - **Equilibrado (padrão):** G1GC com pausas curtas (`-XX:+UseG1GC -XX:MaxGCPauseMillis=50 -XX:+ParallelRefProcEnabled -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:G1HeapRegionSize=16M -XX:+DisableExplicitGC -XX:+AlwaysPreTouch`, ajustando conforme a versão do Java).
  - **PC fraco:** menos RAM, sem `AlwaysPreTouch`, e menos threads de GC.
  - **Java 21+ moderno:** `-XX:+UseZGC -XX:+ZGenerational` quando o hardware permitir.
  - **Personalizado.**
- **Modo Batata (um clique):** no primeiro launch do perfil, escreve um `options.txt` otimizado (render distance 6–8, partículas mínimas, nuvens desligadas, gráficos rápidos, VSync desligado, limite de FPS ajustado), ativa todos os módulos de desempenho do Rixs Client e desativa cosméticos animados pesados.
- **Notebook com duas GPUs (Windows):** opção "Usar GPU dedicada" que grava a preferência de GPU do `javaw.exe` em `HKCU\Software\Microsoft\DirectX\UserGpuPreferences`.
- **Diagnóstico:** tela que mostra CPU, GPU, driver, RAM livre e versão do Java, e avisa sobre driver muito antigo ou modo de economia de energia ativo.

### 2.11 Telas do launcher (todas obrigatórias)

| Tela | Conteúdo principal |
| --- | --- |
| **Início** | Botão JOGAR gigante, seletor de perfil e versão, último servidor, servidores favoritos e novidades da versão (changelog vindo do GitHub Releases). |
| **Perfis** | Grade de perfis, criar, importar e configurar (abas: Geral, Mods, Resource packs, Shaders, Mundos, Screenshots, Logs, Avançado). |
| **Explorar** | Mods, modpacks, resource packs, shaders e datapacks (seção 2.7). |
| **Servidores** | Favoritos do usuário em pastas, ping e jogadores via Server List Ping (protocolo de status), ícone e MOTD do servidor, e Entrar direto. Lista sincronizada com o `servers.dat` do perfil. |
| **Armário (cosméticos locais)** | Cosméticos originais que vêm com o client, equipar, presets de visual e prévia 3D (seção 3.8). |
| **Skins** | Biblioteca local, importar `.png`, prévia 3D, aplicar na conta Microsoft (oficial) ou como skin local na conta offline. |
| **Screenshots** | Galeria de todos os perfis, busca, ordenação, editor simples (cortar, desenhar, texto) e copiar para a área de transferência. |
| **Clipes** | Clipes do Rewind e do Replay, prévia, cortar e exportar MP4 (seção 3.9). |
| **Downloads** | Fila, progresso, pausar e cancelar. |
| **Console** | Logs do jogo em tempo real. |
| **Notificações** | Updates disponíveis, downloads concluídos, crashes e avisos. |
| **Configurações** | Geral, Contas, Java, Jogo (RAM e presets), Downloads, Armazenamento (uso de disco e limpar cache), Notificações, Acessibilidade, Atalhos, Importar (Lunar, Badlion, Prism, TLauncher...), Avançado (canal, logs de debug) e Sobre (versão, licenças de terceiros, "Não afiliado à Mojang/Microsoft"). |

Para **cada tela**, implemente os estados: carregando (skeleton), vazio (com ilustração e ação), erro (mensagem humana e botão tentar de novo), sem internet e sucesso.

### 2.12 Detalhes de experiência

- **Launcher funciona sem internet:** abre perfis já baixados com contas offline ou com a última sessão Microsoft válida.
- **Deep links:** `rixsclient://join?server=play.exemplo.com` e `rixsclient://profile/import?file=...`.
- **Discord Rich Presence** (opcional, local via Discord IPC): "Jogando Rixs Client 1.8.9", com o nome do servidor só se o usuário permitir.
- **Atalhos de teclado:** `Ctrl+Enter` joga, `Ctrl+K` abre busca global (perfis, mods, configurações) e `Ctrl+,` abre configurações.
- **Bandeja do sistema:** jogar o último perfil, status e sair.
- **Acessibilidade:** navegação completa por teclado, foco visível, leitores de tela (rótulos ARIA), contraste AA, opção de reduzir animações e escala de interface de 80% a 150%.
- **Notificações nativas do SO** (opcionais).
- Janela sem moldura com barra própria (minimizar, maximizar, fechar), tamanho mínimo de 1000×640 e lembrar posição e tamanho.

### 2.13 Organização no disco

- Windows: `%APPDATA%\.rixsclient\` · macOS: `~/Library/Application Support/RixsClient/` · Linux: `~/.local/share/rixsclient/` (respeitando `XDG_DATA_HOME`). O usuário pode mudar a pasta (com migração automática).

```
.rixsclient/
├─ launcher.json          # configurações do launcher (sem segredos)
├─ accounts.json          # lista de contas (os tokens ficam no cofre do SO)
├─ meta/                  # manifestos em cache (Mojang, Fabric, Forge...)
├─ libraries/             # compartilhado
├─ assets/                # compartilhado (indexes/ e objects/)
├─ versions/              # jars e JSONs de versão
├─ runtimes/              # Javas baixados
├─ rixsclient/builds/      # jars do Rixs Client por versão
├─ instances/<id>/        # perfis isolados (mods, config, saves, options.txt...)
├─ global/                # pasta de jogo global
├─ skins/                 # biblioteca local de skins
├─ cache/                 # imagens, Explore etc. (pode limpar)
└─ logs/                  # logs do launcher (rotação: 7 dias)
```

## 3. Rixs Client (o client dentro do jogo)

### 3.1 Versões suportadas

| Prioridade | Versão | Base | Motivo |
| --- | --- | --- | --- |
| 1 | **1.8.9** | Legacy Fabric + Mixin, Java 8 | PvP clássico e a maioria dos servidores de minigame. |
| 1 | **1.21.x (mais recente estável)** | Fabric + Mixin | Versão atual e SMP. |
| 2 | **1.20.1** | Fabric | Muitos modpacks e servidores. |
| 2 | **26.x** | Fabric | Versões novas no dia do lançamento ou na mesma semana. |
| 3 | **1.12.2** e **1.16.5** | Legacy Fabric / Fabric | Servidores antigos (Factions, Rankup). |
| 3 | **1.7.10** (opcional, última fase) | Legacy Fabric | Só se houver demanda. |

Para cada versão nova, a meta é ter o Rixs Client funcionando em até 7 dias depois do lançamento do Fabric para ela. Até lá, o launcher oferece a versão "Vanilla + Fabric".

### 3.2 Inicialização (bootstrap)

1. Entrypoint do Fabric (`ClientModInitializer`) carrega o `RixsCore` do módulo `common` e registra o **adaptador da versão** (implementações de `IPlayer`, `IWorld`, `IRenderer`, `IKeybinds`, `INetwork`, `IChat`, `IGui`).
2. Lê a variável de ambiente do launcher e conecta no IPC local (seção 4). Sem launcher (jogo aberto por fora), tudo funciona igual, só sem os recursos de IPC.
3. Carrega a config (`config/rixsclient/`), roda migrações de `schemaVersion` e registra os módulos.
4. **Isolamento de falhas:** cada módulo roda dentro de um `try/catch` nos seus eventos. Se um módulo lançar 3 exceções em 10 segundos, ele é **desligado automaticamente**, aparece um aviso ("O módulo X foi desativado por erro") e o erro vai para o log. O jogo nunca deve fechar por culpa de um módulo.
5. Meta de tempo: o Rixs Client adiciona **no máximo 300 ms** ao tempo de abertura do jogo. Use inicialização preguiçosa (lazy) para módulos desligados.

### 3.3 Núcleo (core)

**Event bus**

- Assinatura por lambda ou anotação `@Subscribe`, com prioridade e eventos canceláveis quando fizer sentido. Sem reflexão no caminho quente: gere os "invokers" uma vez.
- Eventos mínimos: `ClientTick` (pre/post), `RenderHud`, `RenderWorld` (pre/post), `RenderEntity`, `KeyInput`, `MouseInput`, `MouseScroll`, `ChatReceive`, `ChatSend`, `ServerJoin`, `ServerLeave`, `WorldLoad`, `WorldUnload`, `GuiOpen`, `GuiClose`, `ScreenshotTaken`, `PlayerDamage` (só leitura), `AttackEntity` (só leitura, para contadores), `TitleReceive`, `ScoreboardUpdate`, `SoundPlay`, `ResourceReload`, `WindowResize`.
- Eventos de pacote são **somente leitura** e existem só para coisas como contagem de ping e leitura de scoreboard. Nenhum módulo altera ou injeta pacotes de movimento ou combate.

**Sistema de módulos**

- Classe base `Module` com: `id`, nome e descrição (chaves de i18n), categoria, ícone, ligado/desligado, atalho opcional, lista de configurações, `serverSensitive` (pode ser desligado pelas regras de servidor), `incompatibleWith` (lista de módulos), e `hudElements` (se desenha na tela).
- **Tipos de configuração:** booleano, slider (int/float com passo e unidade), modo (enum), cor (RGBA + "chroma" arco-íris + opacidade), atalho, texto, lista editável, posição/escala (HUD), e grupo recolhível. Cada configuração tem valor padrão, botão de resetar e condição de visibilidade (por exemplo, só aparece se outra estiver ligada).

**Configuração**

- Arquivos JSON legíveis em `config/rixsclient/` com `schemaVersion`. Gravação atômica e backup automático dos últimos 5.
- **Perfis de configuração:** "PvP", "Survival", "Gravação", "PC fraco", e os do usuário. Troca rápida por atalho e por servidor ("usar o perfil PvP quando entrar em play.exemplo.com").
- **Exportar e importar** perfil de configuração como arquivo `.rixsconfig` ou como um **código de texto** (Base64 comprimido) para colar e compartilhar no Discord.
- **Importar do Lunar e do Badlion:** tentar ler posições de HUD e módulos ligados dos arquivos de configuração locais deles e converter o que existir de equivalente.

**Atalhos:** gerenciador próprio, com detecção de conflito com os controles do Minecraft e entre módulos, suporte a combinações (Ctrl/Shift/Alt) e botões extras do mouse.

**Notificações in-game (toasts):** canto configurável, fila, ícone, duração e "não perturbe" durante combate (sem toasts se você tomou ou deu dano nos últimos 5 segundos).

**i18n:** os mesmos arquivos de `shared/i18n`, seguindo o idioma escolhido no launcher, com a opção de seguir o idioma do jogo.

### 3.4 RixsUI: o framework de interface

Todo o visual do client é desenhado por um framework próprio, por cima de `render-api`:

- **Primitivas:** retângulos com cantos arredondados, bordas, sombras suaves, gradientes, círculos e arcos, **blur de fundo** (dual Kawase, desativável em PC fraco), imagens e ícones.
- **Fontes:** renderização **MSDF** (texto nítido em qualquer escala) com fonte original do projeto (sugestão: Inter ou Manrope, licença OFL) e acentos do português completos. Opção de usar a fonte do Minecraft nos elementos de HUD.
- **Animações:** easing (cubic, expo, back) e molas, com duração global ajustável e a opção "reduzir animações".
- **Layout:** sistema simples estilo flexbox (linha, coluna, gap, padding, alinhamento) para não posicionar nada "no olho".
- **Componentes:** botão, toggle, slider, dropdown, seletor de cor HSV com conta-gotas e histórico, campo de texto (com seleção, copiar e colar), scroll suave, abas, busca, tooltip, modal e lista virtualizada.
- **Desempenho:** agrupar chamadas de desenho (batching), cachear o texto já montado, e **cache de HUD**: desenhar o HUD num framebuffer e só redesenhar o elemento que mudou (ou a cada N frames, configurável). Meta: o HUD inteiro com 15 elementos custa menos de 0,5 ms por frame.
- **Escala:** respeita a escala de GUI do Minecraft e tem a própria escala (50% a 200%).

### 3.5 Telas do client

- **Menu principal próprio** (pode desligar e voltar ao vanilla): fundo (panorama do jogo com blur, imagem do usuário ou cor sólida), logo Rixs Client, Singleplayer, Multiplayer, Servidores favoritos (entrar direto), Configurações do Rixs Client, Opções, Sair, e versão no canto.
- **Menu de mods (padrão: Right Shift):**
  - Grade de cards com ícone, nome e toggle. Busca instantânea (também por sinônimos: "teclas" encontra Keystrokes), categorias, favoritos e "ligados agora".
  - Clique no card abre o painel de configurações do módulo com prévia ao vivo.
  - Botões: Editar HUD, Perfis de configuração, Cosméticos, Configurações gerais.
- **Editor de HUD:**
  - Arrastar elementos, **encaixe** em grade e em guias (bordas da tela, centro, outros elementos), âncora por canto (o elemento continua no lugar ao mudar a resolução), escala individual, alinhamento do texto, seleção múltipla, **desfazer e refazer**, resetar posição, esconder temporariamente e mostrar contorno de áreas proibidas (hotbar, chat, scoreboard).
  - Todos os elementos de texto compartilham um **estilo global** (cor, fundo, sombra, borda, cantos arredondados, gradiente de duas cores) que pode ser sobrescrito por elemento.
- **Menu de pausa:** botão Rixs Client, salvar clipe do Rewind, abrir pasta de screenshots e trocar perfil de configuração.
- **Lista de servidores melhorada:** pastas, busca, ping com histórico, versão do servidor e botão "copiar IP".

### 3.6 Catálogo de módulos

Legenda: **\[S\]** = sensível para servidores (pode ser desligado pelas regras de servidor). Todos os módulos de HUD têm posição, escala, cor, fundo e "mostrar só em jogo" ou "mostrar também em menus".

**HUD e informação**

| Módulo | O que faz e principais opções |
| --- | --- |
| FPS | FPS atual; opções de média, 1% low e mini gráfico. |
| CPS | Cliques por segundo, esquerdo e direito separados ou juntos. |
| Ping | Ping ao servidor, com cor por faixa e mini gráfico. |
| Keystrokes | W A S D, espaço, mouse esquerdo e direito com CPS; cores normal e pressionado, animação ao apertar, layout compacto ou completo e teclas personalizadas. |
| Armor Status | Durabilidade de cada peça (número, % ou barra), horizontal ou vertical, e item na mão. |
| Potion Status | Efeitos ativos com ícone, nível e tempo; pisca quando faltam menos de 10 segundos. |
| Coordenadas | XYZ, direção, bioma e chunk, com botão para copiar no chat. **\[S\]** |
| Bússola / Direção | Barra de bússola no topo com graus. |
| Relógio | Hora real (12h/24h) e tempo de sessão. |
| Servidor | IP do servidor atual e número de jogadores. |
| Memória | Uso de RAM do jogo. |
| Contador de itens | Flechas, poções, pérolas, blocos e itens personalizados no inventário. |
| Combo | Sequência de hits seus sem tomar dano. |
| Reach Display | Distância do **seu** último hit (só informação). **\[S\]** |
| Velocidade | Blocos por segundo. |
| Pack Display | Resource pack em uso. |
| Saturação | Saturação da fome. |
| Cronômetro e Timers | Cronômetro manual e timers criados pelo usuário. |
| Cooldown (1.9+) | Indicador de recarga de ataque personalizável. |
| Totem/Pop counter | Conta totens usados por jogadores (com base no evento público do jogo). |
| Scoreboard | Escala, posição, fundo, esconder números vermelhos e esconder totalmente. |
| Boss bar | Escala, posição e esconder. |
| Tab list | Ping em números, cabeças dos jogadores e ordem. |
| F3 personalizado | Escolher o que aparece no F3 e deixar mais legível. |
| Hotbar | Estilo, animação de troca de slot e número do slot. |

**PvP e qualidade de vida**

| Módulo | O que faz e principais opções |
| --- | --- |
| Toggle Sprint / Sneak | Correr e agachar travados, com indicador na tela. **\[S\]** |
| Crosshair | Editor de mira em pixels (16×16 e 32×32), cores, desenho com espelhamento, presets, importar imagem, mira dinâmica e cor ao mirar em entidade. |
| Hitboxes | Cores por tipo de entidade, espessura, vetor de visão, e cor diferente quando a entidade está ao seu alcance de ataque. **\[S\]** |
| Hit Color | Cor e opacidade do vermelho de dano nas entidades. |
| Block Outline | Cor, espessura, preenchimento e modo arco-íris. |
| Animações antigas (1.7) | Blockhit, vara, arco, balanço do braço, comer e beber, dano na armadura, no estilo 1.7, cada uma separada. |
| Item Physics | Itens no chão caem deitados e com física simples. |
| Viewmodel / Item Size | Tamanho e posição do item na mão (X, Y, Z, rotação e escala). |
| Low Fire / Low Shield | Fogo e escudo menores na tela. |
| Nametags | Mostrar a própria nametag no F5, fundo, sombra, escala e distância. |
| Partículas | Multiplicador de partículas de crítico e afiada, limite de partículas (desempenho) e esconder tipos. |
| Fullbright | Brilho máximo (gamma). **\[S\]** |
| Zoom | Zoom suave com scroll, nível ajustável e câmera cinemática opcional. **\[S\]** |
| Freelook | Olhar em volta sem virar o personagem. **\[S\]**, desligado por padrão em servidores. |
| Perspective | Atalhos de F5 personalizados (só frente, só trás). |
| Motion Blur | Desfoque de movimento com intensidade. |
| Time / Weather Changer | Horário e clima só na sua tela. |
| Vidro limpo | Vidro sem bordas. |
| Chunk Borders | Bordas de chunk. |
| Waypoints | Pontos marcados com nome, cor, ícone, distância e por mundo/servidor; morte cria waypoint automático. **\[S\]** |
| Minimapa | Terreno, cavernas e waypoints. Entidades (jogadores e mobs) no minimapa ficam desligadas por padrão e são **\[S\]**. |
| Auto GG / Auto Texto | Mensagens automáticas configuráveis ao fim da partida (com detecção por padrão de chat). **\[S\]** e com limite anti-spam. |
| Chat | Horário nas mensagens, agrupar repetidas (x2, x3), histórico maior, copiar mensagem com clique, busca, abas e filtros, destaque e som quando citam seu nick, fundo e largura. |
| Som | Volume por categoria e por som específico (por exemplo, abaixar só o som da chuva). |
| Legendas | Estilo e posição das legendas. |
| Inventário | Fundo com blur, trancar slots contra drop acidental e scroll de itens estilo Mouse Tweaks. |
| Enchant Glint | Cor e velocidade do brilho de encantamento. |
| Durabilidade | Durabilidade em número ou % sobre os itens. |
| Janela | Tela cheia sem bordas, mudar título da janela e travar proporção. |
| Mouse | Raw input (corrige o mouse na 1.8 no Windows) e sensibilidade fina. |
| Screenshot | Copiar para a área de transferência, pasta por data, e print em alta resolução (2× ou 4×). |

**Minigames (com padrões de chat configuráveis)**

Servidores brasileiros têm mensagens diferentes, então tudo de minigame funciona com **pacotes de padrões** (regex) em `shared/server-rules`, um por servidor, mais um genérico. O usuário também pode criar o seu.

- **BedWars:** timers de geração (diamante, esmeralda) a partir do scoreboard e do chat, cor do time na nametag, contador de camas destruídas e finais.
- **SkyWars:** contador de kills e tempo de refil de baús quando o servidor anuncia.
- **Geral:** detectar fim de partida (para Auto GG e para clipe automático), destacar sua colocação e esconder spam de lobby.

**Desempenho (toggles visíveis no menu)**

- Entity Culling, limite de partículas, FPS limitado em menus e com a janela fora de foco ou AFK, cache de HUD, desligar animações de textura e "Modo Batata" (seção 3.7).

**Criadores de conteúdo**

- **Rewind** (gravação retroativa) e **Replay**: seção 3.9.
- **Câmera cinemática:** caminho por pontos (keyframes) com suavização, **apenas em singleplayer e em replays**.
- **Freecam:** **apenas em singleplayer e em replays**, nunca em multiplayer.
- **Modo streamer:** esconde IP do servidor, coordenadas, seu nick e nicks no chat (troca por "Jogador"), mensagens privadas e o caminho de pastas.
- **OBS:** integração opcional via obs-websocket (começar e parar gravação por atalho, marcar momento e trocar cena ao morrer).
- **Esconder HUD avançado:** escolher o que some (só HUD do Rixs Client, só a mão, tudo).

### 3.7 Desempenho (FPS)

**Versões modernas (Fabric):**

- Perfil Rixs Client vem com **Sodium, Lithium, FerriteCore, ModernFix, EntityCulling, ImmediatelyFast e Iris (shaders)**, ou os equivalentes que estiverem mantidos na época. Antes, confira a licença de cada um (alguns, como o Sodium, têm licença que restringe redistribuição): o padrão é **baixar do Modrinth no PC do usuário** na hora de criar o perfil, com créditos na tela Sobre.
- Mantenha uma **matriz de compatibilidade** testada (versão do Minecraft × versão de cada mod), porque Mixins do Rixs Client não podem quebrar com eles.

**1.8.9 (onde o Rixs Client precisa ser forte por conta própria):**

- Entity culling com raycast assíncrono (não desenhar entidades atrás de paredes sólidas; isso é só de desempenho e não revela nada).
- Culling e limite de partículas.
- Cache de HUD e de nametags.
- Otimizações de renderização de chunks (mais threads de build quando a CPU permitir, VBOs ligados por padrão).
- Correções de vazamento de memória conhecidas da 1.8 e trocas de estruturas pesadas por mais leves.
- Limitador de FPS suave (sem "travadinhas" de frame pacing) e FPS reduzido fora de foco.
- Abertura do jogo mais rápida (carregamento de recursos em paralelo).
- Opção de usar OptiFine junto (instalado pelo usuário, seção 2.6), com os módulos do Rixs Client detectando o OptiFine para não duplicar funções (zoom, por exemplo).

**Modo Batata:** um botão que liga todas as otimizações, baixa as configurações gráficas, desliga blur da UI, sombras da UI, cosméticos animados e Motion Blur, e limita partículas.

**Benchmark embutido:** comando `/rixsbench` (só singleplayer) que cria um mundo com seed fixa, faz um percurso de câmera de 60 segundos e mostra FPS médio, 1% low, 0,1% low e tempo de frame. Salva o resultado para comparar "antes e depois". Use isso em toda fase para provar que não houve piora.

### 3.8 Cosméticos (locais)

Sem servidor próprio, os cosméticos são **locais**: aparecem no seu personagem na sua tela (F5, inventário, menu e replays/clipes). Isso já é ótimo para vídeos e prints.

- **Tipos:** capas (incluindo animadas), asas, chapéus, máscaras, mochilas, bandanas, auras e rastros de partículas, pets que seguem o jogador (animação simples, só visual) e **emotes** (atalho e roda de emotes; o personagem faz a animação na sua tela).
- **Formato:** modelos feitos no **Blockbench** (exportados em JSON) e convertidos no build para um formato binário próprio leve (`.hcm`), com texturas num atlas. Emotes com animação por ossos (keyframes) num formato próprio simples (`.hce`).
- **Cosméticos personalizados:** o usuário pode colocar seus próprios modelos e texturas numa pasta `cosmetics/custom/` (com validação de tamanho e formato).
- **Capa por imagem:** importar um PNG e virar capa (com recorte automático no molde certo).
- **Desempenho:** limite de polígonos por cosmético, LOD (versão simplificada de longe), e desligar todos com um clique.
- **Pacote inicial original:** pelo menos 10 capas, 3 asas, 5 chapéus, 2 auras, 2 pets e 6 emotes criados para o projeto (nada copiado).
- **Prepare o terreno:** desenhe o sistema para que, no futuro, um serviço online possa sincronizar cosméticos entre jogadores (interface `CosmeticProvider` com a implementação `LocalCosmeticProvider` agora), sem precisar reescrever nada.

### 3.9 Gravação: Rewind e Replay

**Rewind (gravação retroativa, "salvar o que já aconteceu")**

- Captura os frames do jogo (depois de renderizar, sem o HUD do Rixs Client se o usuário preferir) e manda para o **FFmpeg** com encoder de hardware: NVENC (NVIDIA), Quick Sync (Intel), AMF (AMD) e, como último recurso, x264 `veryfast`.
- Guarda um **buffer circular em disco** com segmentos de 2 segundos; duração configurável de 15 s a 5 min (padrão: 60 s). Ao apertar o atalho (padrão: F8), junta os segmentos num MP4 sem recodificar.
- **Áudio:** áudio do jogo (loopback do sistema: WASAPI no Windows) e microfone opcional, em faixas separadas.
- **Qualidade:** presets 720p30, 1080p60 e "Nativo", com bitrate ajustável. No notebook fraco, use 720p30 com Quick Sync por padrão.
- **Clipe automático (opcional):** salvar ao fazer uma kill, ganhar a partida ou morrer (detectado por padrões de chat).
- Mostra quanto o Rewind custa (FPS e disco) e desliga sozinho se o FPS cair abaixo de um limite.

**Replay**

- Gravar os **pacotes recebidos** do servidor num arquivo local e depois reproduzir como se fosse um mundo, com câmera livre, velocidade, linha do tempo e caminho de câmera.
- Nas versões modernas, ofereça integrar o ReplayMod (baixado do Modrinth no PC do usuário, respeitando a licença GPL) em vez de reescrever. Na 1.8.9, implemente um Replay próprio numa fase avançada.

**Tela de Clipes (no launcher):** lista de clipes com miniatura, assistir, cortar início e fim, renomear, exportar (MP4 H.264 ou vertical 9:16 para Shorts/TikTok/Reels, com recorte central) e abrir pasta.

## 4. Integração, regras por servidor e distribuição

### 4.1 IPC local (launcher ↔ client)

- **Transporte:** named pipe no Windows (`\\.\pipe\rixsclient-<aleatório>`) e Unix domain socket no macOS/Linux (dentro de uma pasta só do usuário, permissão `0600`).
- **Aperto de mão:** o launcher passa `RIXSCLIENT_IPC_PATH` e `RIXSCLIENT_IPC_SECRET` (32 bytes aleatórios, uso único) por variável de ambiente. O client conecta, envia o segredo e a versão do protocolo, e o launcher aceita ou recusa. Segredo errado encerra a conexão.
- **Mensagens:** JSON com `type`, `id`, `version` e `payload`, definidas em `shared/ipc-schema`, com código gerado para Rust, TypeScript e Java. Respostas têm `replyTo`.
- **Mensagens mínimas:**

| Direção | Mensagem | Para quê |
| --- | --- | --- |
| client → launcher | `game.ready` | Jogo carregou; o launcher mostra "Jogando" e pode fechar ou minimizar. |
| client → launcher | `game.status` | Servidor atual (se permitido), mundo, FPS médio, para o Discord RPC e a tela Início. |
| client → launcher | `clip.saved` | Novo clipe do Rewind; aparece na tela Clipes com notificação. |
| client → launcher | `screenshot.taken` | Atualiza a galeria. |
| client → launcher | `crash.imminent` | Erro grave capturado; o launcher já prepara a tela de crash. |
| launcher → client | `config.profile.switch` | Trocar perfil de configuração. |
| launcher → client | `cosmetics.updated` | O usuário mudou o visual no Armário; o jogo recarrega sem reiniciar. |
| launcher → client | `server.join` | Entrar num servidor a partir do launcher com o jogo já aberto. |
| ambos | `ping` / `pong` | Verificar se o outro lado está vivo (a cada 10 s). |

- **Robustez:** se o launcher fechar, o client continua funcionando e para de mandar mensagens. Reconexão automática se o launcher reabrir (com novo segredo, via arquivo temporário protegido).

### 4.2 Regras por servidor

- Arquivo `shared/server-rules/rules.json`, versionado no repositório, empacotado com o client e também publicado nas GitHub Releases para o client baixar a versão mais nova (com assinatura Ed25519; se a assinatura falhar, usa a embutida).
- **Formato:** por servidor, a lista de domínios (com curinga, por exemplo `*.exemplo.com`), os módulos **\[S\]** desligados, os limites (por exemplo, zoom máximo 4×) e o pacote de padrões de chat de minigame (seção 3.6).
- **Padrão seguro:** em qualquer servidor desconhecido, Freelook e entidades no minimapa ficam desligados, e o resto fica ligado.
- O usuário pode **desligar mais coisas** por servidor, mas nunca ligar o que a regra proibiu.
- **Arquivo de contribuição:** documente em `docs/server-rules.md` como donos de servidor podem pedir para adicionar o servidor deles (por pull request ou issue).
- **Avisos:** quando um módulo é desligado por regra, ele aparece acinzentado no menu com o texto "desativado neste servidor".

### 4.3 Distribuição e atualizações

- **Releases no GitHub** com três canais: `stable`, `beta` (pré-release) e `nightly` (build automático do branch principal).
- **Manifesto** `rixsclient-manifest.json` em cada release: versão do launcher, builds do client por versão do Minecraft (URL, SHA-256 e tamanho), versão das regras de servidor e changelog em pt-BR e en-US. O manifesto é **assinado com Ed25519** e a chave pública fica embutida no launcher.
- O updater do Tauri usa o mesmo esquema (arquivo `latest.json` assinado).
- **Assinatura de código:** Windows (certificado de assinatura de código, ou SignPath gratuito para código aberto, para evitar o aviso do SmartScreen), macOS (Developer ID + notarização). Documente o custo e deixe o build funcionar sem assinatura em desenvolvimento.
- **Sem internet ou com o GitHub fora do ar:** o launcher usa o que já tem em cache e avisa "não foi possível verificar atualizações".
- **Limite de requisições:** consultar as releases no máximo a cada 6 horas e usar `ETag` para não gastar o limite da API do GitHub.

## 5. Segurança, legal, desempenho, design e qualidade

### 5.1 Segurança

- **Segredos:** refresh tokens da Microsoft e a chave do CurseForge ficam só no cofre do SO. `accounts.json` guarda só dados públicos (nick, UUID, tipo de conta).
- **Logs limpos:** um filtro central remove de todo log, console e zip de diagnóstico: tokens (padrão JWT e `accessToken`), o segredo do IPC, o nome de usuário do SO dentro de caminhos (`C:\Users\<nome>` vira `C:\Users\<usuário>`) e e-mails.
- **Downloads:** só HTTPS, verificação de hash obrigatória e lista de domínios permitidos no `rixs-core` (Mojang, Microsoft, Fabric, Quilt, Legacy Fabric, Forge, NeoForge, Modrinth, CurseForge, Adoptium, GitHub). Qualquer outro domínio exige confirmação explícita do usuário.
- **Mods de fora:** ao instalar um `.jar` desconhecido (sem hash no Modrinth), mostre um aviso: "Este mod não foi encontrado no Modrinth. Só instale arquivos de fontes confiáveis."
- **Tauri:** CSP rígida, comandos expostos mínimos (allowlist de capabilities do Tauri 2), nenhum `eval`, e sem carregar conteúdo remoto na WebView (notícias e changelog são texto/Markdown sanitizado).
- **Atualizações:** sempre assinadas (seção 4.3), com rollback.
- **Dependências:** `cargo audit`, `pnpm audit` e verificação de dependências Gradle no CI; gerar SBOM (CycloneDX) em cada release.
- **Golpes:** a tela Sobre e o README mostram qual é o **único lugar oficial de download** (as Releases do repositório) e avisam contra "versões premium" ou "leaks" do Rixs Client.

### 5.2 Legal

- Mostrar em Sobre e no README: "Rixs Client não é um produto oficial do Minecraft. Não é aprovado nem associado à Mojang ou à Microsoft." (seguindo as diretrizes de uso da marca Minecraft).
- Não usar o logo, a fonte do logo nem as texturas da Mojang em ícones e artes do Rixs Client.
- **Licença do projeto:** proponha uma (por exemplo, GPL-3.0 para facilitar o uso de mods GPL, ou proprietária com código fechado) e explique a diferença em linguagem simples antes de decidir.
- **Terceiros:** arquivo `THIRD_PARTY_NOTICES.md` gerado automaticamente com todas as bibliotecas e mods usados, licenças e autores, e a mesma lista na tela Sobre.
- **Contas offline:** a UI deixa claro que o modo offline é para singleplayer, LAN e servidores offline, e indica a compra do jogo original. Nunca use termos como "crack" ou "pirata" na interface: use "Conta offline".
- **Privacidade:** sem coleta de dados. Documente isso num `PRIVACY.md` curto.

### 5.3 Metas de desempenho (medidas em todo release)

Máquina de referência: notebook com Intel Core i5 de 10ª geração, GPU integrada Intel UHD, 8 GB de RAM e SSD.

| Item | Meta |
| --- | --- |
| Abrir o launcher (frio) | menos de 2 s até a tela Início |
| RAM do launcher parado | menos de 150 MB |
| RAM do launcher com o jogo aberto (minimizado) | menos de 80 MB, ou 0 se fechar ao jogar |
| Instalador | menos de 20 MB |
| Primeira instalação da 1.8.9 completa | menos de 2 min numa conexão de 50 Mbps |
| Tempo extra de abertura do jogo pelo Rixs Client | menos de 300 ms |
| FPS na 1.8.9 (benchmark, render 8, Modo Batata) | pelo menos 1,5× o vanilla e no mínimo igual ao OptiFine sozinho |
| FPS na 1.21 (benchmark, render 8) | pelo menos igual ao Sodium sozinho (o Rixs Client não pode custar mais de 5%) |
| HUD com 15 elementos | menos de 0,5 ms por frame |
| Rewind ligado (720p30, Quick Sync) | perda de no máximo 10% de FPS |

### 5.4 Design (identidade visual original)

- **Personalidade:** competitivo, limpo e rápido. Visual escuro por padrão, com contraste alto e pouca poluição.
- **Cor de destaque padrão:** vermelho "Rixs" vibrante (proponha 3 opções de tom e uma paleta completa: fundo, superfícies em 3 níveis, texto primário e secundário, sucesso, aviso e erro), com contraste AA verificado. O usuário pode trocar a cor de destaque.
- **Tipografia:** uma fonte sem serifa moderna (Inter, Manrope ou Geist, licença OFL) no launcher e no client.
- **Logo:** já existe uma proposta original em `assets/logo/` (símbolo "R" geométrico com um corte diagonal que sugere um golpe, e o wordmark "RIXS CLIENT"). Use esses SVGs como fonte da verdade; gere a partir deles os ícones de app (16 a 1024 px, `.ico`, `.icns`) e mantenha as versões monocromática e para fundo claro.
- **Tokens de design** num arquivo só (cores, espaçamentos, raios, sombras, durações de animação), usado pelo launcher (Tailwind) e pelo client (RixsUI), para os dois parecerem o mesmo produto.
- **Microinterações:** botão JOGAR com estado de progresso (baixando → verificando → abrindo → jogando), transições curtas (150–250 ms) e nada de animação que atrase o uso.
- **Textos (UX writing) em pt-BR natural**, com frases curtas e sem jargão: "Baixando arquivos do jogo (34%)" em vez de "Resolving libraries".

### 5.5 Qualidade e CI/CD

- **Testes automáticos obrigatórios:**
  - `rixs-core`: parsing de todos os formatos de JSON de versão (com fixtures de 1.7.10, 1.8.9, 1.12.2, 1.16.5, 1.20.1, 1.21.x e 26.x), regras por SO, montagem do comando de launch (teste "golden" comparando com o comando esperado), herança de loaders e UUID offline.
  - `rixs-auth`: fluxo Microsoft com servidor falso (mock) para todas as respostas e erros XSTS.
  - Downloads: retentativa, hash errado, continuação e cancelamento.
  - UI do launcher: testes de componentes (Vitest) e fluxos principais ponta a ponta (Playwright): onboarding, login offline, criar perfil e clicar em JOGAR (com o launch simulado).
  - Client: testes de unidade do `common` (eventos, config, migrações) e testes in-game com Fabric GameTest abrindo um mundo e verificando que os módulos carregam sem erro.
- **CI (GitHub Actions)** em cada pull request: lint (clippy, ESLint, Spotless), testes, build nos 3 sistemas e benchmark rápido do `rixs-core`.
- **Release:** tag `vX.Y.Z` gera os instaladores assinados, os jars do client, o manifesto assinado, o SBOM e o changelog (Conventional Commits).
- **Versionamento:** SemVer para o launcher e para o client (separados), e `schemaVersion` para cada arquivo de configuração.
- **Logs:** níveis (error, warn, info, debug, trace), rotação diária, 7 dias, e um modo "debug" ligado nas configurações para pedir ajuda.
- **Documentação no repositório:** README (o que é, como instalar, como compilar), `docs/ARCHITECTURE.md`, `docs/CONTRIBUTING.md`, `docs/server-rules.md`, `docs/adr/` e um guia "como adicionar um módulo novo" com exemplo completo.

## 6. Roadmap, formato de entrega e critérios de aceite

### 6.0 Modo automático (padrão)

Você trabalha **sozinho, fase por fase, na ordem da tabela 6.1**, sem esperar o usuário pedir a próxima. Funciona como um plano que você mesmo segue e atualiza.

**Ao começar (primeira mensagem):**

1. Crie `docs/PLANO.md`, o plano mestre. Para **cada fase** da tabela 6.1, escreva:
   - objetivo em uma frase simples;
   - lista de tarefas em checkbox (`- [ ]`), pequenas o bastante para cada uma terminar compilando e testada (de 1 a 3 horas de trabalho cada);
   - critério de "pronto" (copiado da tabela 6.1) e os testes automáticos que provam isso;
   - os **pontos de parada** daquela fase (o que precisa do usuário).
2. No topo do `PLANO.md`, mantenha um bloco **Status** sempre atualizado: fase atual, última tarefa concluída, próxima tarefa, bloqueios e a data.
3. Faça um commit `docs: plano mestre` e comece a Fase 0 na mesma resposta.

**Ciclo de cada tarefa (repita até acabar a fase):**

1. **Planejar:** releia o `PLANO.md` e a seção do prompt ligada à tarefa. Se for algo caro de desfazer, registre a decisão num ADR (regra 9 da seção 0.4) e siga com a opção escolhida, sem esperar.
2. **Fazer:** escreva o código e os testes.
3. **Verificar:** compile e rode **todos** os testes (os da fase atual e os das anteriores). Se falhar, corrija e rode de novo. Depois de 3 tentativas sem sucesso na mesma falha, anote o problema em "Bloqueios" no `PLANO.md`, pule para a próxima tarefa que não dependa dela e volte depois.
4. **Salvar:** marque a tarefa como `- [x]`, atualize o bloco Status e faça um commit pequeno (Conventional Commits).

**Ao terminar uma fase:**

1. Confira o critério "pronto" da fase e rode a bateria completa de testes.
2. Crie uma tag `fase-N` no git.
3. Escreva o relatório da fase em `docs/fases/fase-N.md` no formato da seção 6.2 (resumo simples, como rodar, como testar, limitações).
4. Mostre ao usuário um **resumo curto** (3 a 6 frases em português simples) e **siga direto para a próxima fase**, a não ser que ela comece com um ponto de parada.

**Pontos de parada (só aqui você para e espera o usuário):**

| Quando | O que pedir |
| --- | --- |
| Antes da Fase 0 terminar | Escolha da licença (seção 5.2), explicada em linguagem simples, com sua recomendação. Enquanto ele não responde, siga usando a recomendada. |
| Fase 1, ao final | Teste manual: abrir a 1.8.9 e a 1.21.x pela CLI no PC dele (passo a passo para leigo). |
| Início da Fase 2 | O **client ID do Azure** (com o passo a passo para criar o app e pedir liberação à Mojang). Enquanto não chega, faça o fluxo com servidor falso (mock) e pule para a Fase 3, voltando depois. |
| Fases 3, 5, 8 e 9, ao final | Teste manual no PC dele (abrir o launcher, jogar, conferir menu, HUD, cosméticos, clipe). Mande um roteiro com no máximo 10 passos. |
| Fase 11 | Chaves de assinatura (Ed25519, certificados Windows/macOS) e acesso ao repositório do GitHub para publicar releases. |
| Qualquer hora | Algo que só ele pode decidir ou fornecer, ou uma regra inegociável (seção 0.4) que esteja em risco. |

Nos pontos de parada, deixe tudo commitado, explique em pt-BR simples o que precisa e por quê, e espere. Quando ele responder, continue de onde parou.

**Retomar:** se receber "Continue o Rixs Client de onde parou" (ou parecido), leia `docs/PROMPT.md` e `docs/PLANO.md`, rode os testes para confirmar que tudo está verde e continue pela próxima tarefa não marcada.

**Modo manual:** se o usuário escrever "modo manual", faça uma fase por vez e espere ele pedir a próxima. "Modo automático" volta ao padrão.

### 6.1 Fases (nesta ordem; no modo automático você passa de uma para a outra sozinho)

| Fase | Entrega | Pronto quando |
| --- | --- | --- |
| **0. Fundação** | Monorepo, CI básico, lint, tokens de design, proposta de logo e paleta, ADRs iniciais (stack, licença, formato de config). | `pnpm`, `cargo` e `gradle` compilam um "olá mundo" de cada parte no CI nos 3 sistemas. |
| **1. Motor do launcher (CLI)** | `rixs-core` + `rixs-cli`: manifesto, versões, downloads com hash, assets, natives, Java automático, conta offline e launch. | `rixs launch --version 1.8.9 --offline Kevinho` e `--version 1.21.x` abrem o jogo vanilla no Windows, macOS e Linux. |
| **2. Login Microsoft** | `rixs-auth` completo: PKCE e Device Code, Xbox, XSTS, Minecraft, posse do jogo, perfil, cofre do SO, renovação, várias contas e erros em pt-BR. | Login, logout e troca de conta funcionando, e o jogo abre em servidor premium com a conta original. |
| **3. Launcher MVP (UI)** | Tauri + React: onboarding, Início, Contas, Perfis (vanilla), Downloads, Console, Configurações básicas, auto-RAM e presets de JVM. | Alguém leigo instala, loga (offline ou Microsoft) e joga em menos de 2 minutos sem ajuda. |
| **4. Loaders e conteúdo** | Fabric, Quilt, Legacy Fabric, Forge, NeoForge, fluxo do OptiFine, Explorar (Modrinth), CurseForge opcional, `.mrpack`, dependências, resource packs e shaders. | Instalar e jogar um modpack do Modrinth com um clique. |
| **5. Núcleo do client** | `common` + adaptadores 1.8.9 e 1.21.x: bootstrap, event bus, módulos, config e perfis, RixsUI, menu de mods, editor de HUD e os primeiros 10 módulos (FPS, CPS, Ping, Keystrokes, Armor, Potion, Coordenadas, Toggle Sprint, Zoom, Crosshair). | Perfil "Rixs Client 1.8.9" e "Rixs Client 1.21" abrem com o menu Right Shift e o editor de HUD funcionando. |
| **6. Catálogo completo + regras + IPC** | Todos os módulos da seção 3.6, regras por servidor, pacotes de minigame e IPC com o launcher. | Todos os módulos ligam, desligam, salvam e respeitam as regras; o launcher mostra "Jogando". |
| **7. Desempenho** | Otimizações da 1.8.9, perfil moderno com Sodium e companhia, Modo Batata e `/rixsbench`. | Metas da seção 5.3 batidas na máquina de referência, com o relatório do benchmark. |
| **8. Visual** | Cosméticos locais, pacote inicial original, Armário com prévia 3D, Skins (Microsoft e local para offline), menu principal próprio. | Equipar no launcher e ver no jogo sem reiniciar. |
| **9. Criadores** | Rewind, tela de Clipes com corte e exportação 9:16, Screenshots, modo streamer, câmera cinemática e OBS. | Salvar um clipe de 60 s com F8 e exportá-lo vertical, com perda de FPS dentro da meta. |
| **10. Acabamento** | Analisador de crash, importar de outros launchers e clients, acessibilidade, i18n completo (pt-BR, en-US, es-ES), estados vazios e de erro em todas as telas. | Checklist de UX da seção 6.3 inteiro marcado. |
| **11. Lançamento 1.0** | Instaladores assinados, updater, manifesto assinado, canais, README, Sobre e licenças. | Release `v1.0.0` publicada e atualizando sozinha para `v1.0.1` num teste real. |
| **12. Depois do 1.0** | 1.12.2, 1.16.5, 1.20.1, 26.x, Replay na 1.8.9 e novos módulos. | Cada versão nova com o catálogo principal funcionando. |

### 6.2 Formato do relatório de cada fase

Ao terminar cada fase, grave em `docs/fases/fase-N.md` (e mostre ao usuário só o resumo do item 1 e o que precisar dele) nesta ordem:

1. **Resumo em português simples** (3 a 6 frases): o que dá para fazer agora que antes não dava.
2. **Plano que foi seguido** e qualquer decisão tomada (com o ADR criado, se houver).
3. **Árvore de arquivos** criados ou alterados.
4. **Arquivos principais** e o que cada um faz (o código fica no repositório; nada de "...resto igual" em arquivo novo).
5. **Como rodar**, com os comandos exatos para Windows, macOS e Linux, incluindo o que instalar antes (Rust, Node, pnpm, JDK) e as versões.
6. **Como testar**, com os testes automáticos (`cargo test`, `pnpm test`, `./gradlew test`) e um roteiro de teste manual passo a passo.
7. **Limitações conhecidas** e o que ficou para depois.
8. **Próxima fase** e se ela começa com um ponto de parada (por exemplo, o client ID do Azure).

Regras de trabalho:

- Nunca quebre o que já funcionava. Rode os testes das fases anteriores antes de entregar.
- Commits pequenos com mensagens no padrão Conventional Commits.
- Se uma fase for grande demais, divida em partes (5a, 5b...) no `PLANO.md` e siga normalmente.
- Se o contexto da conversa estiver quase cheio, termine a tarefa atual, commite, atualize o Status do `PLANO.md` e avise: "Abra uma conversa nova e mande: Continue o Rixs Client de onde parou."
- Se algo deste prompt estiver errado ou desatualizado (uma API mudou, uma versão exige outro Java), **siga a realidade atual**, explique a diferença e atualize `docs/PROMPT.md`.

### 6.3 Critérios de aceite do Rixs Client 1.0

**Launcher**

- [ ] Instala sem administrador nos 3 sistemas e abre em menos de 2 s.
- [ ] Login Microsoft (PKCE e Device Code) com erros explicados em pt-BR.
- [ ] Conta offline com UUID compatível com o vanilla e aviso claro sobre servidores premium.
- [ ] Baixa, verifica e repara qualquer versão de lançamento da 1.7.10 à mais nova.
- [ ] Java certo baixado sozinho para cada versão.
- [ ] Perfis isolados e globais, exportar e importar `.rixspack` e `.mrpack`.
- [ ] Fabric, Quilt, Legacy Fabric, Forge e NeoForge instalam sozinhos; OptiFine pelo fluxo guiado.
- [ ] Explorar instala mods com dependências e avisa conflitos.
- [ ] Crash mostra causa provável e solução em pt-BR.
- [ ] Funciona sem internet com o que já foi baixado.
- [ ] Nenhum token aparece em log, console ou zip de diagnóstico.
- [ ] Atualiza sozinho com assinatura verificada e rollback.

**Client**

- [ ] 1.8.9 e 1.21.x com o catálogo completo da seção 3.6.
- [ ] Menu de mods com busca, editor de HUD com encaixe e desfazer, e perfis de configuração com exportar por código.
- [ ] Nenhum recurso da lista proibida da regra 1.
- [ ] Regras por servidor funcionando, com aviso "desativado neste servidor".
- [ ] Um módulo com erro é desligado sozinho sem fechar o jogo.
- [ ] Metas de FPS e de custo de HUD da seção 5.3 batidas e documentadas pelo `/rixsbench`.
- [ ] Cosméticos locais e skin local para conta offline.
- [ ] Rewind salva clipes e a tela de Clipes exporta em 16:9 e 9:16.

**Geral**

- [ ] Todos os textos em pt-BR, en-US e es-ES.
- [ ] Acessibilidade: teclado, leitor de tela, contraste AA e redução de animações no launcher.
- [ ] README, Sobre, `THIRD_PARTY_NOTICES.md` e `PRIVACY.md` completos.
- [ ] CI verde nos 3 sistemas e release `v1.0.0` publicada.

---

**■ FIM DO PROMPT**
