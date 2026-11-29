# Fase 1. Motor do launcher (CLI): relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-1` · **Escopo:** só 1.8.9

## 1. Resumo simples

Agora o Rixs Launcher já sabe abrir o Minecraft 1.8.9 sozinho, por linha de comando, com uma conta offline.
Ele baixa tudo dos servidores oficiais da Mojang (jogo, bibliotecas, sons e o Java 8 certo), confere cada arquivo, e baixa vários ao mesmo tempo (a 1.8.9 inteira ficou pronta em 7 segundos neste servidor).
Também lê os logs do jogo, esconde qualquer senha ou token, e percebe quando o jogo fecha com erro, mostrando onde está o relatório de crash.
Testado aqui: a 1.8.9 abriu até o menu principal.

## 2. Decisões

- O UUID da conta offline foi conferido com o próprio Java: é idêntico ao do vanilla (inventários em servidores offline continuam funcionando).
- Java: runtimes oficiais da Mojang primeiro; se não houver para o sistema, Adoptium; para Java 8 em Mac M1/M2/M3, Azul Zulu.
- O núcleo continua sabendo abrir outras versões vanilla (testado com os JSONs de 1.7.10 a 26.3), mas o produto foca só na 1.8.9.

## 3. Arquivos principais (`crates/rixs-core/src`)

| Arquivo | O que faz |
| --- | --- |
| `paths.rs`, `settings.rs` | Pastas de dados por sistema e `launcher.json` com migrações |
| `manifest.rs` | Lista de versões da Mojang, com cópia para usar sem internet |
| `version.rs`, `rules.rs`, `library.rs`, `maven.rs` | Lê o JSON da versão, aplica regras por sistema e monta a lista de bibliotecas e natives |
| `download.rs` | Motor de download (16 ao mesmo tempo, retentativa, continuação, SHA-1) |
| `assets.rs` | Sons e traduções do jogo |
| `java.rs` | Acha e baixa o Java certo |
| `launch.rs`, `jvm.rs`, `natives.rs` | Monta o comando do jogo, presets de JVM e natives |
| `process.rs` | Abre o jogo, lê os logs e detecta crash |
| `install.rs` | Junta tudo numa instalação |
| `crates/rixs-auth/src/offline.rs` | Conta offline (nick e UUID) |
| `crates/rixs-cli/src/main.rs` | Comando `rixs` |

## 4. Como rodar (no seu PC)

Com Rust instalado (veja a Fase 0), na pasta do projeto:

```bash
cargo run --release -p rixs-cli --bin rixs -- launch --version 1.8.9 --offline SeuNick
```

Outros comandos: `rixs versions`, `rixs install 1.8.9`, `rixs verify 1.8.9`, `rixs java` e `--dry-run` para só ver o comando.

## 5. Como testar

Automático: `cargo test --workspace` (64 testes no núcleo, incluindo um teste "golden" do comando completo da 1.8.9).

Manual (🛑 é aqui que preciso de você):

1. Rode o comando da seção 4 trocando `SeuNick` pelo seu nick.
2. Espere o download (na primeira vez, cerca de 350 MB com o Java).
3. O Minecraft 1.8.9 deve abrir no menu principal.
4. Entre num mundo singleplayer e ande um pouco.
5. Feche o jogo: a linha de comando deve dizer "Jogo fechado normalmente".
6. Me diga se funcionou e qual é o seu sistema (Windows, Mac Intel, Mac M1/M2/M3 ou Linux).

## 6. Limitações conhecidas

- Ainda é só linha de comando: o botão Jogar do launcher chega na Fase 3.
- No Mac com Apple Silicon a 1.8.9 usa um Java 8 da Azul; ainda não foi testado num Mac de verdade.
- Detecção de Java instalado no Windows procura nas pastas comuns, ainda não lê o registro do Windows.

## 7. Próxima fase

**Fase 2: login Microsoft.** Começa com ponto de parada: precisa do client ID do Azure. Enquanto ele não chega, sigo com o login simulado e adianto a Fase 3 (interface do launcher).
