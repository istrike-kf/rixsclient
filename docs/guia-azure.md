# Guia: liberar o login com conta Microsoft (client ID do Azure)

Para o Rixs Launcher aceitar contas originais, ele precisa de um "cadastro" na Microsoft (um **app** no Microsoft Entra) e da **liberação da Mojang** para esse cadastro usar a API do Minecraft. Você só faz isso **uma vez**. Leva uns 15 minutos para fazer e de alguns dias a algumas semanas para a Mojang aprovar.

## Parte 1: criar o app (15 minutos)

1. Entre em **https://entra.microsoft.com** com uma conta Microsoft sua (de preferência uma conta só do projeto).
   - Se pedir para criar um "locatário"/"tenant", aceite o padrão gratuito.
2. No menu da esquerda: **Aplicativos → Registros de aplicativo → Novo registro**.
3. Preencha:
   - **Nome:** `Rixs Launcher`
   - **Tipos de conta com suporte:** escolha **"Somente contas Microsoft pessoais"** (*Personal Microsoft accounts only*). Isso é importante.
   - **URI de Redirecionamento:** escolha a plataforma **"Cliente público/nativo (móvel e desktop)"** e escreva `http://127.0.0.1`
4. Clique em **Registrar**.
5. Na página que abrir, copie o **ID do aplicativo (cliente)**. É um código assim: `1a2b3c4d-1234-5678-9abc-def012345678`. **Esse é o client ID.**
6. Ainda no app, vá em **Autenticação** e, em **Configurações avançadas**, ligue **"Permitir fluxos de clientes públicos"** (*Allow public client flows*) → **Sim** → **Salvar**. Isso libera o login por código (para quem não consegue abrir o navegador).

Não crie "segredo do cliente" (*client secret*): o launcher não usa e não deve ter um.

## Parte 2: pedir a liberação à Mojang

Apps novos precisam ser aprovados pela Mojang antes de entrar no Minecraft.

1. Acesse o formulário oficial: **https://aka.ms/mce-reviewappid** (formulário "Minecraft: Java Edition – App ID Review").
2. Informe o **client ID** da parte 1, o nome `Rixs Launcher`, que é um **launcher de Minecraft gratuito**, e o link do repositório (https://github.com/istrike-kf/rixsclient).
3. Envie e aguarde o e-mail de aprovação.

Enquanto não for aprovado, o launcher mostra: *"Este launcher ainda está esperando a Mojang liberar o login com conta Microsoft."* Contas offline continuam funcionando normalmente.

## Parte 3: me mandar o client ID

Me mande só o **client ID** (o código da parte 1, passo 5). Ele **não é segredo**: fica dentro do launcher, como em todos os launchers. Eu coloco na configuração de build (`RIXS_MSA_CLIENT_ID`) e no CI.

Para testar antes de eu embutir, dá para rodar assim:

```bash
RIXS_MSA_CLIENT_ID=seu-client-id cargo run -p rixs-cli --bin rixs -- login
```

## O que **não** fazer

- Não use o client ID de outro launcher.
- Não compartilhe a senha da conta Microsoft com ninguém (nem comigo): só o client ID.
