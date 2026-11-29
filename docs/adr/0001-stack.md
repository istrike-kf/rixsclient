# 0001. Stack do projeto

- **Status:** aceita
- **Data:** 2026-11-29

## Contexto

O Rixs Client tem duas partes (launcher e client dentro do jogo) e precisa rodar bem em notebook fraco (seção 0.3, pilar 1).

## Decisão

- **Launcher:** Tauri 2 (Rust) + React 19 + TypeScript + Vite + Tailwind CSS 4 + Zustand + TanStack Query + Framer Motion.
- **Núcleo:** crates Rust (`rixs-core`, `rixs-auth`, `rixs-mods`, `rixs-ipc`) que rodam sem interface, testáveis pela CLI `rixs`.
- **Client:** Java + Fabric (moderno) e Legacy Fabric (1.8.9/1.12.2), com Mixin. Gradle (Kotlin DSL).
- **Monorepo:** Cargo workspace na raiz, `pnpm` em `launcher/`, Gradle em `client/`.

## Alternativas consideradas

| Opção | Prós | Contras |
| --- | --- | --- |
| **Tauri 2** (escolhida) | 60–120 MB de RAM, instalador de 10–15 MB, núcleo nativo em Rust | WebView varia por sistema; exige libs WebKitGTK no Linux |
| Electron | WebView igual em todo lugar, ecossistema enorme | 300+ MB de RAM e instalador de 80+ MB: fere o pilar de desempenho |

## Consequências

- O CI precisa instalar WebKitGTK no Linux.
- Toda lógica pesada fica em Rust; a UI só chama comandos Tauri.
- Versões fixadas na época da decisão: Rust 1.97, Node 22, pnpm 10, Vite 8, TypeScript 6.0 (o typescript-eslint ainda não suporta o TypeScript 7), Gradle 8.14, JDK 21 para compilar (o `common` compila para Java 8).
