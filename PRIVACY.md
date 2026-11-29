# Privacidade

O Rixs Client e o Rixs Launcher **não têm servidores próprios e não coletam dados**. Não há telemetria, analytics nem contas do Rixs.

## O que fica no seu computador

- Contas: nome e UUID em `accounts.json`; os tokens da Microsoft ficam no cofre do sistema (Windows Credential Manager, Keychain do macOS ou Secret Service no Linux), nunca em arquivo de texto e nunca nos logs.
- Configurações, perfis, skins importadas, capas escolhidas, configurações do mod e resultados do `/rixsbench`.

## Com quem o launcher conversa

| Serviço | Para quê |
| --- | --- |
| Microsoft / Xbox Live / Minecraft Services | login da conta oficial |
| Mojang (piston-meta, resources) | baixar o Minecraft e os assets |
| Legacy Fabric e Maven | baixar o loader |
| Adoptium | baixar o Java |
| Modrinth | buscar e baixar mods e resource packs |
| GitHub Releases (deste repositório) | atualizar o launcher e o mod |

Essas requisições seguem as políticas de cada serviço. Nada é enviado ao projeto Rixs.

## No jogo

As capas e a skin escolhidas no Armário aparecem **só na sua tela**. A comunicação entre o jogo e o launcher fica no próprio computador (127.0.0.1, com um segredo aleatório por sessão).
