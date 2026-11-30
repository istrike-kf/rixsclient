# Login Microsoft (conta original)

O launcher já tem o login Microsoft completo (Microsoft → Xbox Live → XSTS → Minecraft), com o
token guardado no cofre do Windows. Ele só precisa de um **client ID** de um app do Azure que a
Mojang tenha liberado para a API do Minecraft. É o mesmo caminho que todo launcher de terceiros
usa (Prism, Lunar, Badlion): cada um tem o seu app aprovado. Não existe atalho seguro para pular
isso, e usar o client ID de outro launcher é se passar por ele.

## 1. Criar o app no Azure (grátis)

1. Entre em <https://portal.azure.com> com a sua conta Microsoft.
2. **Microsoft Entra ID → Registros de aplicativo → Novo registro.**
   - Nome: `Rixs Client`.
   - Tipos de conta: **Somente contas Microsoft pessoais**.
   - URI de redirecionamento: plataforma **Cliente público/nativo (móvel e desktop)**, valor
     `http://127.0.0.1` (o launcher usa uma porta aleatória; para esse tipo de app a porta é
     ignorada). Se o portal reclamar, adicione também `http://localhost`.
3. Em **Autenticação**, ligue **Permitir fluxos de cliente público** (é o que deixa entrar pelo
   código no celular, se o navegador não abrir).
4. Copie o **ID do aplicativo (cliente)** da página de visão geral. Ele não é segredo.

## 2. Pedir a liberação da Mojang

Apps novos recebem o erro "app não aprovado" até a Mojang liberar o client ID para a API do
Minecraft. Peça pelo formulário oficial: <https://aka.ms/mce-reviewappid> (informe o client ID e
explique que é um launcher de uso pessoal). A resposta costuma levar alguns dias.

## 3. Colocar o client ID no build

No GitHub: **Settings → Secrets and variables → Actions → aba Variables → New repository
variable**:

- Nome: `RIXS_MSA_CLIENT_ID`
- Valor: o client ID copiado no passo 1.

Os workflows **Instaladores (teste)** e **Release** já passam essa variável para o build; o
próximo instalador sai com o login Microsoft ligado.

Para testar sem gerar outro instalador, dá para definir a variável de ambiente
`RIXS_MSA_CLIENT_ID` no Windows antes de abrir o launcher (ela tem prioridade sobre a do build).

## Erros comuns

- **"App não aprovado pela Mojang"**: falta o passo 2 (ou ainda não foi respondido).
- **Sem conta Xbox / conta de menor / país**: o launcher mostra a explicação e o link certo.
- **Conta sem o jogo**: a conta Microsoft não tem o Minecraft Java comprado.
