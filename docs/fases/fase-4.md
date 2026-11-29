# Fase 4. Loaders e conteúdo: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-4` · **Escopo:** só 1.8.9

## 1. Resumo simples

O perfil "Rixs Client 1.8.9" agora roda sobre o **Legacy Fabric**, a base que permite colocar mods na 1.8.9 (e onde o próprio Rixs Client vai rodar na Fase 5).
Tem uma tela nova, **Explorar**, que busca mods, resource packs e modpacks da 1.8.9 no Modrinth, com ícone, descrição, versões e botão Instalar. Ao instalar, o launcher mostra antes o que vai entrar, inclusive as dependências, e avisa se algo não combina com o que você já tem.
Cada perfil ganhou o botão **Conteúdo**: ligar e desligar mods sem apagar, remover, procurar atualizações, voltar para a versão anterior, e ordenar os resource packs (com a imagem do pack).
Dá para **arrastar** um `.jar`, `.zip` ou `.mrpack` para a janela, e importar modpacks do Modrinth.
O **OptiFine** entra pelo fluxo guiado: o launcher abre o site oficial, você baixa, e ele acha o arquivo na pasta Downloads e instala.

Testado no app real: instalei o AxolotlClient pelo Explorar (com a Legacy Fabric API como dependência), cliquei em JOGAR e a 1.8.9 abriu com o Legacy Fabric e o mod carregado.

| | |
| --- | --- |
| ![Explorar com resultados reais do Modrinth](img/fase-4-explorar.png) | ![Instalar com dependência](img/fase-4-instalar.png) |

## 2. Decisões

- **Legacy Fabric** (não o Fabric das versões novas): é a versão da comunidade feita para a 1.8.9. Ele traz um LWJGL corrigido; a junção de versões foi ajustada para que a biblioteca do loader substitua a do jogo com o mesmo nome.
- **Se o servidor do Legacy Fabric cair** (aconteceu durante os testes, erro 502), o launcher tenta 3 vezes e, se continuar fora, usa a versão que já está instalada no PC. Assim dá para jogar sem internet.
- **Explorar sempre filtra para a 1.8.9** (e mods só com Legacy Fabric). Hoje o Modrinth tem 74 mods assim, por isso o próprio Rixs Client vai trazer os módulos principais.
- **OptiFine** vira um perfil próprio (vanilla + OptiFine via LaunchWrapper), porque na 1.8.9 ele não funciona junto com o Legacy Fabric. O launcher só aceita o arquivo encontrado na pasta Downloads com o nome oficial e nunca redistribui o OptiFine.
- **`.mrpack`**: só packs da 1.8.9; caminhos perigosos (`../`) e downloads de endereços desconhecidos são recusados antes de criar o perfil.
- **CurseForge ficou para depois** (era opcional): exige a chave de cada usuário e quase todo o conteúdo de 1.8.9 para Legacy Fabric está no Modrinth.

## 3. Arquivos principais

| Caminho | O que é |
| --- | --- |
| `crates/rixs-mods/src/legacy_fabric.rs` | Instala o Legacy Fabric (com reserva offline) |
| `crates/rixs-mods/src/modrinth.rs` | Cliente da API do Modrinth |
| `crates/rixs-mods/src/content.rs` | Mods e resource packs do perfil |
| `crates/rixs-mods/src/optifine.rs` | Fluxo guiado do OptiFine |
| `crates/rixs-mods/src/mrpack.rs` | Importação de modpacks |
| `launcher/src-tauri/src/content.rs` | Comandos do launcher para tudo isso |
| `launcher/src/pages/Explore.tsx` | Tela Explorar |
| `launcher/src/components/ContentModal.tsx`, `InstallDialog.tsx`, `OptiFineFlow.tsx` | Conteúdo do perfil, instalação, OptiFine |

## 4. Como usar

No launcher: **Explorar** → escolha Mods, Resource packs ou Modpacks → **Instalar**. Em **Perfis** → **Conteúdo** para gerenciar.

Pela linha de comando:

```bash
cargo run -p rixs-cli --bin rixs -- mods search hud
```

```bash
cargo run -p rixs-cli --bin rixs -- launch --version 1.8.9 --loader legacy-fabric --offline SeuNick
```

## 5. Como testar

Automático:

```bash
cargo test --workspace
```

```bash
cd launcher && pnpm lint && pnpm test && pnpm e2e
```

Teste contra o Modrinth de verdade (usa a internet): `cargo test -p rixs-mods -- --ignored`.

Manual (no seu PC):

1. Abra o launcher e vá em **Explorar**.
2. Instale o **AxolotlClient** no perfil Rixs Client 1.8.9 (confira que a Legacy Fabric API aparece como dependência).
3. Clique em **JOGAR**: no menu do jogo deve aparecer o botão "AxolotlClient Options".
4. Feche o jogo. Em **Perfis → Conteúdo**, desligue o AxolotlClient e jogue de novo: o botão some.
5. Instale um resource pack, ligue e confira no jogo.
6. (Opcional) Crie um perfil vanilla, escolha OptiFine e siga o passo a passo.

## 6. Limitações conhecidas

- O OptiFine não foi testado com o arquivo real (não dá para baixar automaticamente, pela licença dele). A detecção, o JSON da versão e as regras foram testados; a etapa que prepara o arquivo do OptiFine precisa do seu teste.
- Arrastar arquivos só funciona no app (não no modo navegador).
- CurseForge adiado.

## 7. Próxima fase

**Fase 5: o núcleo do Rixs Client dentro do jogo** (menu de mods no Right Shift, editor de HUD e os 10 primeiros módulos).
