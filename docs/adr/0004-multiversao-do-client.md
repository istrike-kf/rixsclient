# 0004. Como o client suporta várias versões do Minecraft

- **Status:** aceita
- **Data:** 2026-11-29

## Contexto

O client precisa rodar na 1.8.9 (Legacy Fabric, Java 8) e nas versões modernas (Fabric, Java 21+). O prompt sugere Stonecutter ou subprojetos por versão.

## Decisão

**Subprojetos Gradle por versão** (`client/versions/<versão>/`), cada um com o seu Loom, os seus Mixins e um adaptador fino. Toda a lógica fica em `client/common` (Java 8, sem `net.minecraft`) e `client/render-api`.

## Alternativas

| Opção | Prós | Contras |
| --- | --- | --- |
| **Subprojetos por versão** (escolhida) | Simples de entender; cada versão compila e testa sozinha; 1.8.9 e 1.21 são tão diferentes que quase nada seria compartilhado por pré-processador | Algum código de adaptador repetido |
| Stonecutter (pré-processador) | Um arquivo para várias versões com comentários condicionais | Difícil de ler para iniciantes; ruim entre versões muito distantes (1.8.9 × 1.21) |

## Consequências

- Um teste (`ArchitectureTest`) garante que `common` nunca importe `net.minecraft` nem `com.mojang`.
- O `common` compila com `--release 8` para rodar na 1.8.9.
