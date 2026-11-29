# Regras por servidor

Lista versionada de módulos que cada servidor proíbe (regra 2 da seção 0.4 do `docs/PROMPT.md`).
O client desliga esses módulos ao entrar no servidor e mostra "desativado neste servidor".

Para adicionar um servidor, inclua um item em `server-rules.json` com o link das regras oficiais em `source`.
O arquivo é validado pelos testes contra `server-rules.schema.json`.
