# ADR 0005: Rixs Client pelo LaunchWrapper, junto com o OptiFine

**Status:** aceita (2026-11-29). Substitui a parte da ADR do Legacy Fabric que tratava do mod.

## Contexto

O dono quer o OptiFine sempre junto com o Rixs Client na 1.8.9, como na Lunar e na Badlion. O
OptiFine não é compatível com o Legacy Fabric na 1.8.9. O projeto é de uso pessoal, com repositório
privado, e o OptiFine vem do arquivo que o dono baixa no site oficial (não é redistribuído).

## Decisão

- O código continua escrito com os nomes do Yarn (Legacy Looming), mas o jar final é remapeado para
  os nomes originais do jogo (`official`) e leva dentro o Mixin 0.7.11 e o ASM 5.2.
- O perfil Rixs usa a versão `1.8.9-rixs-optifine-<versão>`: LaunchWrapper com
  `--tweakClass optifine.OptiFineTweaker` primeiro e depois o `MixinTweaker`. Sem OptiFine (só em
  desenvolvimento), o `RixsTweaker` faz o papel de tweaker principal.
- Todos os Mixins têm o descritor completo do método, porque nos nomes originais vários métodos
  têm o mesmo nome curto.
- O OptiFine é obrigatório no perfil Rixs: sem ele, o launcher pede para instalar.

## Consequências

- Testado com o OptiFine HD_U_M5: os 37 módulos, cosméticos e HUD funcionam por cima dele.
- Mods do Legacy Fabric (Modrinth) não carregam mais no perfil Rixs; resource packs continuam.
