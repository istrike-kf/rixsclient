# Como lançar uma versão

Tudo é feito pelo GitHub Actions (`.github/workflows/release.yml`) quando você envia uma tag `v*`.
Antes da **primeira** release, configure as chaves uma única vez.

## 1. Gerar as chaves (no SEU computador, uma vez só)

São dois pares de chaves. As **privadas nunca** vão para o código, para o chat ou para issues:
só para os *secrets* do GitHub e para um backup seu (gerenciador de senhas).

**Chave do manifesto do mod (Ed25519):**

```bash
cargo run -p rixs-cli --bin rixs -- release keygen
```

**Chave do updater do launcher (Tauri):**

```bash
cd launcher && pnpm tauri signer generate -w ~/.rixs-updater.key
```

Ele pede uma senha (guarde-a) e mostra a chave pública.

## 2. Colocar no GitHub

Em *Settings → Secrets and variables → Actions* do repositório:

| Tipo | Nome | Valor |
| --- | --- | --- |
| Secret | `RIXS_MANIFEST_KEY` | chave PRIVADA do `rixs release keygen` |
| Variable | `RIXS_MANIFEST_PUBKEY` | chave PÚBLICA do `rixs release keygen` |
| Secret | `TAURI_SIGNING_PRIVATE_KEY` | conteúdo do arquivo `~/.rixs-updater.key` |
| Secret | `TAURI_SIGNING_PRIVATE_KEY_PASSWORD` | a senha que você escolheu |
| Variable | `TAURI_UPDATER_PUBKEY` | conteúdo do arquivo `~/.rixs-updater.key.pub` |

## 3. Publicar

1. Atualize a versão em `Cargo.toml` (workspace), `launcher/package.json`, `launcher/src-tauri/tauri.conf.json` e `client/gradle.properties`.
2. Faça o commit e crie a tag:

```bash
git tag v1.0.0
```

```bash
git push origin v1.0.0
```

3. O Actions cria uma release **rascunho** com: instaladores (Windows `.exe`/`.msi`, macOS `.dmg` universal, Linux `.AppImage`/`.deb`), `latest.json` do updater, o jar do mod, `rixsclient-manifest.json` + `.sig` e `SHA256SUMS.txt`.
4. Confira e clique em **Publish**. A partir daí, os launchers instalados oferecem a atualização (Configurações → Sobre) e baixam o mod novo sozinhos, conferindo a assinatura e o SHA-256.

## Segurança

- O launcher só aceita o manifesto do mod assinado com a chave cuja parte pública foi embutida no build; e só usa o jar se o SHA-256 bater.
- O updater do Tauri só instala pacotes assinados com a chave do updater.
- Se uma chave privada vazar: gere outra, troque os secrets/variables e publique uma versão nova; quem estiver na versão antiga precisa baixar o instalador manualmente.
- Builds locais (sem as variáveis) não baixam nada: usam o mod compilado em `rixsclient/builds/` e não se atualizam.
- Os instaladores ainda **não** são assinados com certificado de código (Windows/macOS). O Windows SmartScreen e o Gatekeeper vão avisar na primeira execução. Para tirar o aviso é preciso comprar um certificado (fora do escopo por enquanto).
