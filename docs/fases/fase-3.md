# Fase 3. Launcher MVP (interface): relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-3`

## 1. Resumo simples

O launcher agora tem telas de verdade: boas-vindas, Início com o botão JOGAR grande, Perfis, Contas, Downloads, Console e Configurações.
Na primeira vez ele pergunta o idioma, o visual (tema e cor), a conta e mostra o que o seu PC tem, sugerindo a RAM certa.
O botão **JOGAR** funciona de verdade: baixa o que falta (mostrando a %), verifica, abre o Minecraft 1.8.9 e mostra "Jogando". Isso foi testado no app real: clicar em JOGAR abriu o jogo.
Os logs do jogo aparecem coloridos no Console, com busca, e se o jogo fechar com erro aparece um aviso com o relatório de crash.
Tudo em português, inglês e espanhol, e funciona pelo teclado (Ctrl+Enter joga, Ctrl+, abre as configurações).

| | |
| --- | --- |
| ![Início no app real](img/fase-3-inicio-app-real.png) | ![Boas-vindas](img/fase-3-boas-vindas.png) |
| ![Perfis](img/fase-3-perfis.png) | ![Novo perfil](img/fase-3-novo-perfil.png) |
| ![Contas](img/fase-3-contas.png) | ![Configurações no tema claro](img/fase-3-configuracoes-claro.png) |

## 2. Decisões

- **Janela sem moldura do sistema**, com barra própria (minimizar, maximizar, fechar) e tamanho mínimo de 1000×640.
- **Backend simulado** (`launcher/src/api/mock.ts`): a interface também roda num navegador comum (`pnpm dev`) e nos testes, sem o Tauri. No app, sempre é usado o backend de verdade.
- **Perfis** em `instances/<id>/profile.json` (com `schemaVersion`). Apagar manda para a lixeira (`instances/.trash`), que é esvaziada depois de 7 dias. O perfil "Rixs Client 1.8.9" é criado sozinho.
- **RAM automática**: 2 GB para a 1.8.9, nunca mais da metade da RAM em PCs com 8 GB ou menos; PCs com até 8 GB ou 4 núcleos ganham o preset "PC fraco".
- **"Fechar o launcher" ao abrir o jogo**: a janela some enquanto o jogo roda e o launcher sai quando o jogo fechar (se o launcher saísse na hora, o jogo fecharia junto).
- O **onboarding** tem 4 passos: "Importar de outros launchers" (5º passo) chega na Fase 10, junto com o importador.

## 3. Arquivos principais

| Caminho | O que é |
| --- | --- |
| `crates/rixs-core/src/profiles.rs` | Perfis (criar, editar, duplicar, lixeira) |
| `crates/rixs-core/src/memory.rs` | Leitura do hardware e RAM recomendada |
| `launcher/src-tauri/src/commands.rs` | Comandos de contas, perfis e configurações |
| `launcher/src-tauri/src/play.rs` | Botão JOGAR: instalar, abrir, logs e crash por eventos |
| `launcher/src/api/` | Tipos, ponte com o Rust e backend simulado |
| `launcher/src/state/store.ts` | Estado da interface (zustand) |
| `launcher/src/pages/` | Telas |
| `launcher/src/components/` | Barra de título, menu, botão JOGAR, formulários |
| `launcher/e2e/` | Testes Playwright |

## 4. Como rodar

```bash
cd launcher && pnpm install && pnpm tauri dev
```

Só a interface no navegador (backend simulado): `pnpm dev` e abra http://localhost:1420.

## 5. Como testar

Automático:

```bash
cargo test --workspace
```

```bash
cd launcher && pnpm lint && pnpm test && pnpm e2e
```

Manual (🛑 3.10, no seu PC):

1. Rode `pnpm tauri dev` na pasta `launcher` (ou o app compilado).
2. Passe pelas boas-vindas: escolha o idioma, o tema e crie uma conta offline com o seu nick.
3. No Início, clique em **JOGAR**. O botão deve mostrar "Baixando… %", "Verificando", "Abrindo" e "Jogando".
4. O Minecraft 1.8.9 abre. Jogue um pouco e feche pelo "Quit Game".
5. O botão volta para "JOGAR". Abra **Console** e veja os logs.
6. Crie um perfil novo em **Perfis** com outra quantidade de RAM e jogue com ele.
7. Em **Configurações**, troque para o tema claro e para inglês.
8. Me conte o que achou confuso ou feio.

## 6. Limitações conhecidas

- Escolha de ícone/cor do perfil, screenshots, servidores, armário, skins e clipes chegam nas próximas fases.
- O perfil "Rixs Client" ainda abre a 1.8.9 vanilla: o mod entra nas Fases 4 e 5.
- O login Microsoft na interface mostra a mensagem clara de que falta o client ID (🛑 2.0).
- As traduções das telas novas foram escritas por mim; vale uma revisão de alguém nativo no espanhol.

## 7. Próxima fase

**Fase 4: Legacy Fabric para a 1.8.9, OptiFine e a tela Explorar (mods do Modrinth).**
