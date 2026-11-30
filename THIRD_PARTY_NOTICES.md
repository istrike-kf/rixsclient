# Avisos de terceiros

O Rixs Client usa os projetos abaixo. Obrigado a todos!

| Projeto | Uso | Licença |
| --- | --- | --- |
| [Tauri](https://tauri.app) | casca desktop do launcher | Apache-2.0 / MIT |
| [React](https://react.dev) | interface do launcher | MIT |
| [Tailwind CSS](https://tailwindcss.com) | estilos | MIT |
| [zustand](https://github.com/pmndrs/zustand) | estado da interface | MIT |
| [skinview3d](https://github.com/bs-community/skinview3d) | prévia 3D no Armário | MIT |
| [three.js](https://threejs.org) | usado pelo skinview3d | MIT |
| [TanStack Query](https://tanstack.com/query) | cache de requisições | MIT |
| [Framer Motion](https://motion.dev) | animações | MIT |
| [tokio](https://tokio.rs), [reqwest](https://github.com/seanmonstar/reqwest), [serde](https://serde.rs) | núcleo em Rust | MIT / Apache-2.0 |
| [ed25519-dalek](https://github.com/dalek-cryptography/curve25519-dalek) | assinatura do manifesto | BSD-3-Clause |
| [Fabric Loader](https://fabricmc.net) e [Legacy Fabric](https://legacyfabric.net) | carregar o mod na 1.8.9 | Apache-2.0 |
| [Mixin](https://github.com/SpongePowered/Mixin) | ganchos no jogo | MIT |
| [Gson](https://github.com/google/gson) | config do mod | Apache-2.0 |

A lista completa das dependências (com versões) está nos arquivos `Cargo.lock`, `launcher/pnpm-lock.yaml` e nos `build.gradle` do client.

## Minecraft

Minecraft é marca da Mojang Synergies AB. O Rixs Client **não** distribui arquivos do jogo: o launcher baixa tudo dos servidores oficiais da Mojang, e é preciso ter uma conta que possua o jogo para jogar online. O OptiFine também não é redistribuído (o launcher só instala o arquivo que você baixou do site oficial).

Não é um produto oficial do Minecraft. Não é aprovado nem associado à Mojang ou à Microsoft.

## Recursos visuais

- Ícones de módulos e de cosméticos, e os sprites de interface (cards, painel, abas, interruptores, chips, caixa de texto), vêm do **Smash Client** (MIT), do mesmo autor deste projeto. Os sprites foram recoloridos para as cores do Rixs por `scripts/gen-ui-sprites.py`.
- Fonte **Poppins** (SIL Open Font License 1.1), no jogo e nos títulos do launcher: `licenses/POPPINS-OFL.txt`.
