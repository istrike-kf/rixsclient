# Fase 11. Lançamento: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-11` · **Escopo:** só 1.8.9, versão enxuta (competição)

## Resumo simples

- **Release automática:** ao enviar uma tag `v1.0.0`, o GitHub Actions gera os instaladores do launcher para Windows, macOS (universal) e Linux, o jar do mod, o manifesto assinado e o `SHA256SUMS.txt`, tudo numa release rascunho.
- **Mod sempre atualizado e seguro:** o launcher baixa o mod da última release, mas só aceita se a assinatura Ed25519 do manifesto bater com a chave embutida no build e se o SHA-256 do jar bater. Sem internet, usa a última cópia já verificada.
- **Atualização do launcher:** em Configurações → Sobre, "Verificar atualizações" e "Atualizar e reiniciar" (plugin updater do Tauri, pacotes assinados).
- **Ferramentas:** `rixs release keygen` (gera as chaves no seu PC) e `rixs release manifest` (usado pelo CI).
- **Documentos:** README atualizado, `LICENSE` (GPL-3.0-or-later), `PRIVACY.md`, `THIRD_PARTY_NOTICES.md` e o guia `docs/lancamento.md`.

## 🛑 O que só você pode fazer

Gerar as chaves no seu computador e colocar nos secrets/variables do GitHub, seguindo [`docs/lancamento.md`](../lancamento.md). Sem isso, o workflow de release para com um erro explicando o que falta. Nunca cole as chaves privadas no chat.

## Como testar

1. Configure as chaves (passo acima).
2. Envie uma tag de teste, por exemplo `v0.1.0`, e espere o Actions terminar.
3. Instale o launcher da release, jogue no perfil Rixs (o mod é baixado e conferido) e veja em Sobre que a atualização está ligada.

## Ficou para depois

Assinatura de código dos instaladores (certificado pago para Windows/macOS), SBOM, Flatpak e canal beta.
