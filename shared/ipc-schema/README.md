# Esquema IPC

`ipc.schema.json` define as mensagens entre o launcher e o jogo (seção 4 do `docs/PROMPT.md`).
Ninguém escreve essas mensagens à mão: os tipos de Rust (`crates/rixs-ipc`), TypeScript e Java são gerados a partir daqui (gerador entra na Fase 6).

Ao mudar uma mensagem de forma incompatível, aumente `x-protocolVersion` e a constante `PROTOCOL_VERSION` em `crates/rixs-ipc`.
