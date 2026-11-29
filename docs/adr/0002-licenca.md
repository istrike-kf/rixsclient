# 0002. Licença do projeto

- **Status:** proposta (🛑 aguardando a escolha do dono do projeto; até lá vale a recomendada)
- **Data:** 2026-11-29

## Contexto

A seção 5.2 pede para propor uma licença e explicar em linguagem simples antes de decidir.

## Opções, em linguagem simples

| | GPL-3.0 (recomendada) | MIT | Código fechado (proprietária) |
| --- | --- | --- | --- |
| Qualquer um pode ver o código? | Sim | Sim | Não |
| Alguém pode copiar e fazer um client "rival"? | Pode, **mas é obrigado a abrir o código dele também** e dar crédito | Pode, e pode fechar o código dele | Não, sem sua permissão |
| Dá para usar mods e bibliotecas GPL (vários mods de Minecraft são) | Sim | Não dá para embutir | Não dá para embutir |
| Passa confiança ("não tem vírus nem cheat escondido")? | Muita | Muita | Menos |
| Você pode vender ou mudar a licença depois? | Só do código que é 100% seu | Sim | Sim |

## Recomendação

**GPL-3.0-or-later.** O projeto é gratuito, quer confiança da comunidade (anti-cheat e segurança) e vai conviver com mods GPL. A GPL impede que alguém pegue o Rixs Client, feche o código e venda como "versão premium".

Os arquivos já estão marcados com `GPL-3.0-or-later` (`Cargo.toml`). Se o dono escolher outra, troca-se num commit só.

## Observação

A marca (nome "Rixs Client" e logo) **não** é coberta pela licença do código. Isso deve ficar escrito no README: quem fizer uma cópia precisa usar outro nome e outra logo.
