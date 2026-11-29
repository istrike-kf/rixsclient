# Fases 6, 7 e 8: o que ficou de fora e entrou agora

**Concluído em:** 2026-11-29 · **Tag:** `fases-6-7-8-extras`

## Resumo simples

**Fase 6 (catálogo e minigames)**: agora são 37 módulos.
- **Chat:** horário nas mensagens e mensagens repetidas viram uma só com (x2), (x3).
- **Scoreboard:** sem os números vermelhos (padrão) ou escondido.
- **Contorno de bloco** (cor e espessura), **Hora e clima** só na sua tela, **Fogo baixo**, **Perspectiva** (segure F para ver de trás ou de frente), **Bordas de chunk** e **Sua nametag** no F5.
- **Minigames:** kills, kills finais, camas e mortes da partida no HUD. **Auto GG** manda "gg" quando a partida acaba (uma vez, com 15 s de intervalo mínimo; desliga sozinho onde o servidor proíbe).
- Os padrões de chat ficam em `shared/minigame-packs/minigame-packs.json`: um pacote genérico (português e inglês) e um modelo para adicionar servidores. Não inventei padrões de servidores específicos: cada servidor brasileiro escreve diferente, então é melhor adicionar copiando mensagens reais.

**Fase 7 (desempenho)**, tudo no módulo Desempenho:
- **Entity Culling:** entidades totalmente escondidas atrás de blocos não são desenhadas (testes de visão espaçados e com limite por tick).
- FPS limitado nos menus (60) e quando você fica 5 minutos parado (30).
- Opção de parar as texturas animadas (água, lava, fogo).

**Fase 8 (visual)**:
- **Capa animada** "Rixs animada" (brilho vermelho passando).
- **Chapéus 3D:** cartola e coroa. **Asas 3D:** Rixs e Anjo, que batem mais rápido quando você pula.
- Tudo escolhido no Armário do launcher, só na sua tela. As texturas são originais e geradas por `scripts/gen-cosmetics.py`.

## Testado

No jogo (1.8.9, Linux): 37 módulos carregados, sem erros de Mixin; hora fixa, bordas de chunk, cartola, asas e capa animada aparecendo no F5. Testes automáticos novos para chat, perspectiva, pacotes de minigame, Auto GG, limites de FPS e cosméticos.

Não deu para testar num servidor de verdade: o Scoreboard (não aparece em singleplayer) e os padrões de minigame com mensagens reais.

## Ainda fica para depois

Animações 1.7, minimapa, waypoints, freelook, hitboxes, item physics, otimização de chunks e cosméticos visíveis para outros jogadores (precisaria de servidor).
