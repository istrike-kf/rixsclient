# Fase 5. Núcleo do client: relatório

**Concluída em:** 2026-11-29 · **Tag:** `fase-5` · **Escopo:** só 1.8.9

## 1. Resumo simples

O Rixs Client agora existe **dentro do jogo**: é um mod do Legacy Fabric para a 1.8.9.
Ele traz HUD com FPS, CPS, Ping, Keystrokes, Armadura, Poções e Coordenadas, além de Toggle Sprint, Zoom (tecla C) e Mira personalizada.
**Right Shift** abre o menu de mods (cards com busca, ligar/desligar e engrenagem de configurações). **Editar HUD** deixa arrastar tudo com encaixe nas bordas, no centro e nos outros elementos, mudar o tamanho com a rodinha e desfazer com Ctrl+Z.
As configurações ficam salvas por perfil (PvP, e os que você criar), com backup automático e exportação por código para colar no Discord.
Se um módulo der erro 3 vezes em 10 segundos, ele se desliga sozinho e avisa no chat: o jogo nunca fecha por culpa dele.

Testado no jogo de verdade (1.8.9 + Legacy Fabric, neste servidor): o mod carregou em pt-BR, o HUD apareceu no mundo, o menu abriu no Right Shift, o editor de HUD moveu e salvou a posição, e a mira e as coordenadas apareceram.

## 2. Decisões

- O mod é `client/versions/1.8.9` (Loom 1.16.1 + Legacy Looming, mappings 1.8.9+build.604). Tudo que não depende do jogo fica em `client/common` (testado sem o Minecraft).
- Os Mixins só **leem** o jogo (tick, desenho do HUD, teclas, rodinha, campo de visão, mira). Nada de pacotes nem combate: nenhum recurso da lista proibida.
- Nomes de perfil sem acento no arquivo (alguns PCs não aceitam UTF-8 em nome de arquivo).
- O Gradle do client foi para a 9.4 (exigência do Loom).

## 3. Como testar (no seu PC)

```bash
./scripts/build-mod.sh
```

Depois abra o launcher e jogue com o perfil **Rixs Client 1.8.9** (o launcher copia o mod para a pasta `mods`). No jogo: Right Shift → menu; Editar HUD; segure C para o zoom.

## 4. Limitações conhecidas

- O zoom não muda a sensibilidade do mouse ainda.
- Ainda sem fonte própria (usa a do Minecraft) nem desfoque de fundo.
- O mod ainda não vem pelo GitHub Releases: isso entra na Fase 11.
