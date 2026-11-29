# 0003. Formato dos arquivos de configuração

- **Status:** aceita
- **Data:** 2026-11-29

## Decisão

- Todos os arquivos de configuração (launcher e client) são **JSON legível**, com o campo `schemaVersion` (inteiro) na raiz.
- Ao ler um arquivo com `schemaVersion` antigo, roda-se uma cadeia de migrações (`v1 → v2 → v3...`), cada uma testada com um arquivo de exemplo.
- Gravação **atômica**: escreve em `arquivo.json.tmp` e renomeia. O client mantém backup dos últimos 5.
- **Nunca** há segredos nesses arquivos: tokens e chaves vão para o cofre do sistema.

## Alternativas

| Opção | Prós | Contras |
| --- | --- | --- |
| **JSON** (escolhida) | Lido nativamente por Rust (serde), TS e Java; usuário consegue editar e colar no Discord | Sem comentários |
| TOML | Aceita comentários, bonito para humanos | Biblioteca extra no Java 8 do client; aninhamento confuso para HUD |
| Binário | Pequeno e rápido | Impossível de ler ou consertar à mão |
