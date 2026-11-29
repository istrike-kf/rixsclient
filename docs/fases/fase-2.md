# Fase 2. Login Microsoft: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-2` (local)

## 1. Resumo simples

O launcher já sabe entrar com conta Microsoft (original), do jeito oficial: abrindo o navegador ou com um código para digitar em outro aparelho.
Depois do login ele confere se a conta tem o Minecraft, pega o nick e a skin, e guarda a sessão no cofre de senhas do sistema (nunca em arquivo comum).
Ao abrir o jogo de novo ele renova a sessão sozinho, sem pedir login.
Erros como "sem conta Xbox" ou "conta de menor fora da Família Microsoft" aparecem explicados em português, inglês e espanhol, com o link para resolver.
Contas offline e Microsoft ficam juntas na mesma lista.
**Falta só uma coisa sua:** o client ID do Azure (veja `docs/guia-azure.md`). Até lá, tudo foi testado com um servidor falso que imita a Microsoft.

## 2. Decisões

- Client ID configurável por variável de build `RIXS_MSA_CLIENT_ID` (embutido) ou de ambiente (para testes).
- Endereços dos serviços podem ser trocados por `RIXS_AUTH_*_URL`, mas só aceitam `https://` ou `http://` em 127.0.0.1 (para testes): ninguém consegue apontar o login para um site falso remoto.
- No cofre fica um JSON com o refresh token e o último token do Minecraft; `accounts.json` só tem nome, UUID e tipo.

## 3. Arquivos principais (`crates/rixs-auth/src`)

| Arquivo | O que faz |
| --- | --- |
| `config.rs` | Client ID e endereços |
| `pkce.rs` | PKCE e o servidor local que recebe o retorno do navegador |
| `oauth.rs` | Login pelo navegador, por código e renovação |
| `xbox.rs` | Xbox Live → XSTS → Minecraft → posse do jogo → perfil |
| `error.rs`, `i18n.rs` | Erros traduzidos (textos em `shared/i18n`) |
| `vault.rs` | Cofre do sistema (e um cofre em memória para testes) |
| `accounts.rs` | Lista de contas, sessão e renovação silenciosa |
| `testing.rs`, `examples/servidor_falso.rs` | Servidor falso da Microsoft/Xbox/Mojang |

## 4. Como usar (CLI)

```bash
cargo run -p rixs-cli --bin rixs -- login --offline SeuNick
```

```bash
cargo run -p rixs-cli --bin rixs -- login
```

```bash
cargo run -p rixs-cli --bin rixs -- accounts
```

```bash
cargo run -p rixs-cli --bin rixs -- launch --version 1.8.9 --account SeuNick
```

`rixs login --device-code` entra com código; `rixs logout <nome>` sai e esquece a conta.

## 5. Como testar

Automático: `cargo test -p rixs-auth` (29 testes: login pelo navegador com PKCE, por código, renovação silenciosa, refresh expirado, cada erro XSTS, conta sem o jogo, client ID não aprovado, contas misturadas, nenhum token em `accounts.json` ou em logs).

Servidor falso para testar à mão: `cargo run -p rixs-auth --features testing --example servidor_falso` e use as variáveis que ele mostrar.

## 6. Limitações conhecidas

- Login Microsoft real só depois do client ID aprovado pela Mojang (🛑 2.0).
- Neste servidor de desenvolvimento não há cofre de senhas do sistema; o login falso chegou até a etapa de guardar a sessão e parou com mensagem clara. Em Windows, macOS e Linux com desktop o cofre existe.
- Troca de skin e capas oficiais ficam para a Fase 8.

## 7. Próxima fase

**Fase 3: interface do launcher** (telas, contas, perfis e botão JOGAR).
