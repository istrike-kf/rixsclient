# Fase 7. Desempenho: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-7` · **Escopo:** só 1.8.9, versão enxuta (competição)

## Resumo simples

- **Modo Batata** (no editor do perfil e ligado sozinho no onboarding quando o PC é fraco): antes de abrir o jogo, o launcher deixa o `options.txt` leve (distância 6, sem nuvens, partículas mínimas, gráficos rápidos, sem VSync, sem sombras), mantendo suas teclas e o idioma.
- **Módulo Desempenho** (ligado por padrão): com a janela fora de foco, o FPS cai para 15 (economiza CPU, GPU e bateria); e limita as partículas por segundo (400 por padrão), o que ajuda muito em PvP com muitos críticos.
- **`/rixsbench`** (só singleplayer): gira a câmera por 60 segundos e mostra no chat o FPS médio, o 1% low e o 0,1% low. O resultado fica salvo em `config/rixsclient/bench/` para comparar antes e depois. O comando nunca vai para o servidor.

## Como testar

1. Ligue o Modo Batata no perfil e jogue: confira em Opções → Vídeo que a distância está em 6.
2. Num mundo singleplayer, digite `/rixsbench` no chat e espere 60 segundos.
3. Troque de janela com o jogo aberto: o FPS cai; volte e ele sobe.

## Ficou para depois

Entity culling, otimizações de chunks e de memória da 1.8.9, cache de HUD em framebuffer e a comparação automática com o OptiFine.
