# Fase 8. Visual: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-8` · **Escopo:** só 1.8.9, versão enxuta (competição)

## Resumo simples

- **Armário no launcher** (nova aba na barra lateral): prévia 3D da skin com capa (skinview3d), grade de capas (Nenhuma, Rixs, Carbono, Brasa, Brasil), importar skin PNG (64×64 ou 64×32, até 64 KB) e escolher o modelo (clássico ou fino).
- **Capas e skin locais no jogo:** o launcher grava a escolha em `config/rixsclient/launcher.json` antes de abrir o jogo. A capa aparece só na sua tela (os outros jogadores não veem). A skin importada só é usada em contas offline; com conta Microsoft vale a skin oficial.
- **Menu principal próprio:** logo do Rixs Client, botões grandes e um botão "Menu do Minecraft" para voltar ao menu original (a escolha fica salva; dá para religar no menu de mods, módulo "Menu principal").

## Como testar

1. No launcher, abra **Armário**, escolha uma capa e (com conta offline) importe uma skin.
2. Jogue no perfil Rixs: o menu principal novo aparece.
3. Entre num mundo e aperte F5: a capa aparece nas costas e a skin no corpo.

## Problemas encontrados e corrigidos

- Sem a Legacy Fabric API, a 1.8.9 não lê as texturas que estão dentro do jar do mod (a logo e as capas apareciam como o quadriculado roxo e preto). Agora o mod lê o PNG do próprio jar e registra como textura dinâmica (`Textures.java`).
- Na yarn da 1.8.9, os nomes `getCapeId()` e `getSkinId()` estão **invertidos** (`getSkinId()` devolve a capa). O mixin foi ajustado e documentado.
- Correções nas Fases 6 e 7: o módulo Desempenho, as regras por servidor, o envio do status pelo IPC e o `/rixsbench` não estavam ligados no núcleo (uma edição automática não tinha sido aplicada). Agora estão ligados e o `RixsCoreTest` confere tudo junto.

## Ficou para depois

Asas, chapéus e outros cosméticos 3D, capas animadas, cosméticos visíveis para outros jogadores do Rixs (precisa de servidor) e emotes.
