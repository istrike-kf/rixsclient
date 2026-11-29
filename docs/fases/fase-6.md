# Fase 6. Catálogo + regras por servidor + IPC: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-6` · **Escopo:** só 1.8.9, versão enxuta (competição)

## Resumo simples

O Rixs Client agora tem **24 módulos**. Os 13 novos são: Bússola, Relógio, Servidor, Memória, Contador de itens, Combo, Reach Display, Velocidade, Pack Display, Saturação, Cronômetro, Toggle Sneak e Fullbright.
**Regras por servidor:** ao entrar num servidor da lista (`shared/server-rules/server-rules.json`), os módulos proibidos ali se desligam, aparecem como "Bloqueado aqui" no menu e voltam ao sair.
**IPC:** o launcher e o jogo conversam por uma conexão local (só 127.0.0.1) com segredo de uso único. O launcher mostra "Jogando em play.servidor.com" embaixo do botão JOGAR.

Testado: o mod abriu pelo launcher com 24 módulos e a conexão IPC ficou estabelecida entre os dois processos.

## Decisões

- IPC por TCP em 127.0.0.1 com segredo de 32 bytes (em vez de named pipe/Unix socket): funciona igual nos 3 sistemas e só aceita conexões locais; a comparação do segredo não vaza tempo.
- Combo e Reach só observam o golpe (Mixin de leitura em `attackEntity`).
- Módulos sensíveis (Coordenadas, Reach, Zoom, Toggle Sneak, Fullbright) podem ser bloqueados pelas regras.

## Ficou para depois (fora do prazo da competição)

Scoreboard, Tab list, F3, Hotbar, Hitboxes, Hit Color, Block Outline, animações 1.7, Item Physics, Freelook, Minimapa, Waypoints, Chat, Som e os demais do catálogo da seção 3.6, além dos pacotes de minigame.
