//! Releases do Rixs Client: manifesto assinado (Ed25519) e download verificado do mod.
//!
//! A cada release, o CI publica `rixsclient-manifest.json` e `rixsclient-manifest.json.sig`
//! (assinatura Ed25519 dos bytes exatos do manifesto, em base64). O launcher só aceita o
//! manifesto se a assinatura bater com a chave pública embutida no build, e só usa o jar se o
//! SHA-256 bater com o do manifesto.

use base64::Engine as _;
use base64::engine::general_purpose::STANDARD as B64;
use ed25519_dalek::{Signature, Signer as _, SigningKey, Verifier as _, VerifyingKey};
use serde::{Deserialize, Serialize};
use sha2::{Digest as _, Sha256};
use std::path::{Path, PathBuf};

/// Onde ficam os arquivos da última release.
pub const LATEST_URL: &str = "https://github.com/istrike-kf/rixsclient/releases/latest/download";
/// Nome do manifesto publicado em cada release.
pub const MANIFEST_NAME: &str = "rixsclient-manifest.json";

/// Chave pública (base64, 32 bytes) embutida no build pela variável `RIXS_MANIFEST_PUBKEY`.
/// Sem ela (builds locais), o launcher não baixa o mod e usa só o build local.
#[must_use]
pub fn public_key() -> Option<&'static str> {
    option_env!("RIXS_MANIFEST_PUBKEY").filter(|k| !k.trim().is_empty())
}

/// Manifesto de uma release.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Manifest {
    /// Versão do Rixs Client (ex.: `1.0.0`).
    pub version: String,
    /// Jars do mod, um por versão do Minecraft.
    pub mods: Vec<ModAsset>,
}

/// Um jar do mod.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ModAsset {
    /// Versão do Minecraft (ex.: `1.8.9`).
    pub minecraft: String,
    /// Nome do arquivo na release.
    pub file: String,
    /// SHA-256 em hexadecimal.
    pub sha256: String,
    /// Tamanho em bytes.
    pub size: u64,
}

/// Erros da verificação e do download.
#[derive(Debug, thiserror::Error)]
pub enum ReleaseError {
    #[error("chave pública inválida")]
    BadKey,
    #[error("assinatura do manifesto inválida: o arquivo pode ter sido adulterado")]
    BadSignature,
    #[error("manifesto inválido: {0}")]
    BadManifest(String),
    #[error("a release não tem o mod para o Minecraft {0}")]
    NoMod(String),
    #[error("o arquivo baixado não confere com o manifesto (SHA-256 diferente)")]
    HashMismatch,
    #[error("falha de rede: {0}")]
    Network(#[from] reqwest::Error),
    #[error("falha de disco: {0}")]
    Io(#[from] std::io::Error),
}

fn decode32(b64: &str) -> Result<[u8; 32], ReleaseError> {
    B64.decode(b64.trim())
        .ok()
        .and_then(|v| <[u8; 32]>::try_from(v).ok())
        .ok_or(ReleaseError::BadKey)
}

/// SHA-256 em hexadecimal.
#[must_use]
pub fn sha256_hex(bytes: &[u8]) -> String {
    hex::encode(Sha256::digest(bytes))
}

/// Confere a assinatura e lê o manifesto.
///
/// # Errors
/// Chave ou assinatura inválida, ou JSON quebrado.
pub fn verify_manifest(
    bytes: &[u8],
    signature_b64: &str,
    public_key_b64: &str,
) -> Result<Manifest, ReleaseError> {
    let key =
        VerifyingKey::from_bytes(&decode32(public_key_b64)?).map_err(|_| ReleaseError::BadKey)?;
    let sig = B64
        .decode(signature_b64.trim())
        .ok()
        .and_then(|v| <[u8; 64]>::try_from(v).ok())
        .ok_or(ReleaseError::BadSignature)?;
    key.verify(bytes, &Signature::from_bytes(&sig))
        .map_err(|_| ReleaseError::BadSignature)?;
    serde_json::from_slice(bytes).map_err(|e| ReleaseError::BadManifest(e.to_string()))
}

/// Assina o manifesto (usado pelo CI). `private_key_b64` é a semente de 32 bytes em base64.
///
/// # Errors
/// Chave inválida.
pub fn sign(bytes: &[u8], private_key_b64: &str) -> Result<String, ReleaseError> {
    let key = SigningKey::from_bytes(&decode32(private_key_b64)?);
    Ok(B64.encode(key.sign(bytes).to_bytes()))
}

/// Chave pública (base64) de uma chave privada (base64).
///
/// # Errors
/// Chave inválida.
pub fn public_of(private_key_b64: &str) -> Result<String, ReleaseError> {
    let key = SigningKey::from_bytes(&decode32(private_key_b64)?);
    Ok(B64.encode(key.verifying_key().to_bytes()))
}

/// Gera um par novo a partir de 32 bytes aleatórios: (privada, pública), em base64.
#[must_use]
pub fn keypair_from_seed(seed: [u8; 32]) -> (String, String) {
    let key = SigningKey::from_bytes(&seed);
    (
        B64.encode(key.to_bytes()),
        B64.encode(key.verifying_key().to_bytes()),
    )
}

/// Monta o manifesto a partir dos jars (`(versão do Minecraft, caminho)`).
///
/// # Errors
/// Falha ao ler algum jar.
pub fn build_manifest(version: &str, jars: &[(String, PathBuf)]) -> std::io::Result<Manifest> {
    let mut mods = Vec::new();
    for (mc, path) in jars {
        let bytes = std::fs::read(path)?;
        mods.push(ModAsset {
            minecraft: mc.clone(),
            file: path
                .file_name()
                .map(|n| n.to_string_lossy().into_owned())
                .unwrap_or_default(),
            sha256: sha256_hex(&bytes),
            size: bytes.len() as u64,
        });
    }
    Ok(Manifest {
        version: version.to_owned(),
        mods,
    })
}

/// Garante que `dest` tem o jar do mod da última release, verificado.
/// Não baixa de novo se o arquivo local já confere. Devolve a versão da release.
///
/// # Errors
/// Rede, assinatura, hash ou disco.
pub async fn ensure_mod(
    http: &reqwest::Client,
    base_url: &str,
    public_key_b64: &str,
    minecraft: &str,
    dest: &Path,
) -> Result<String, ReleaseError> {
    let manifest_bytes = http
        .get(format!("{base_url}/{MANIFEST_NAME}"))
        .send()
        .await?
        .error_for_status()?
        .bytes()
        .await?;
    let sig = http
        .get(format!("{base_url}/{MANIFEST_NAME}.sig"))
        .send()
        .await?
        .error_for_status()?
        .text()
        .await?;
    let manifest = verify_manifest(&manifest_bytes, &sig, public_key_b64)?;
    let asset = manifest
        .mods
        .iter()
        .find(|m| m.minecraft == minecraft)
        .ok_or_else(|| ReleaseError::NoMod(minecraft.to_owned()))?;
    if std::fs::read(dest).is_ok_and(|b| sha256_hex(&b).eq_ignore_ascii_case(&asset.sha256)) {
        return Ok(manifest.version);
    }
    let jar = http
        .get(format!("{base_url}/{}", asset.file))
        .send()
        .await?
        .error_for_status()?
        .bytes()
        .await?;
    if !sha256_hex(&jar).eq_ignore_ascii_case(&asset.sha256) {
        return Err(ReleaseError::HashMismatch);
    }
    if let Some(parent) = dest.parent() {
        std::fs::create_dir_all(parent)?;
    }
    crate::fsutil::write_atomic(dest, &jar)?;
    Ok(manifest.version)
}

#[cfg(test)]
mod tests {
    use super::*;

    const SEED: [u8; 32] = [7; 32];

    fn signed() -> (Vec<u8>, String, String) {
        let (private, public) = keypair_from_seed(SEED);
        let m = Manifest {
            version: "1.0.0".into(),
            mods: vec![ModAsset {
                minecraft: "1.8.9".into(),
                file: "rixsclient-1.8.9.jar".into(),
                sha256: sha256_hex(b"jar"),
                size: 3,
            }],
        };
        let bytes = serde_json::to_vec_pretty(&m).unwrap();
        let sig = sign(&bytes, &private).unwrap();
        (bytes, sig, public)
    }

    #[test]
    fn accepts_valid_signature() {
        let (bytes, sig, public) = signed();
        let m = verify_manifest(&bytes, &sig, &public).unwrap();
        assert_eq!(m.version, "1.0.0");
        assert_eq!(public_of(&keypair_from_seed(SEED).0).unwrap(), public);
    }

    #[test]
    fn rejects_tampered_manifest() {
        let (mut bytes, sig, public) = signed();
        let i = bytes.iter().position(|&b| b == b'1').unwrap();
        bytes[i] = b'9';
        assert!(matches!(
            verify_manifest(&bytes, &sig, &public),
            Err(ReleaseError::BadSignature)
        ));
    }

    #[test]
    fn rejects_other_key() {
        let (bytes, sig, _) = signed();
        let (_, other) = keypair_from_seed([9; 32]);
        assert!(matches!(
            verify_manifest(&bytes, &sig, &other),
            Err(ReleaseError::BadSignature)
        ));
        assert!(matches!(
            verify_manifest(&bytes, &sig, "curta"),
            Err(ReleaseError::BadKey)
        ));
    }

    #[tokio::test]
    async fn downloads_and_checks_hash() {
        use tokio::io::{AsyncReadExt as _, AsyncWriteExt as _};
        let (bytes, sig, public) = signed();
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let addr = listener.local_addr().unwrap();
        tokio::spawn(async move {
            loop {
                let Ok((mut s, _)) = listener.accept().await else {
                    return;
                };
                let (bytes, sig) = (bytes.clone(), sig.clone());
                tokio::spawn(async move {
                    let mut buf = [0u8; 2048];
                    let n = s.read(&mut buf).await.unwrap_or(0);
                    let req = String::from_utf8_lossy(&buf[..n]);
                    let path = req.split_whitespace().nth(1).unwrap_or("").to_owned();
                    let body: Vec<u8> = if path.ends_with(".sig") {
                        sig.into_bytes()
                    } else if path.ends_with(".json") {
                        bytes
                    } else {
                        b"jar".to_vec()
                    };
                    let head = format!(
                        "HTTP/1.1 200 OK\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",
                        body.len()
                    );
                    let _ = s.write_all(head.as_bytes()).await;
                    let _ = s.write_all(&body).await;
                });
            }
        });
        let dir = tempfile::tempdir().unwrap();
        let dest = dir.path().join("builds/rixsclient-1.8.9.jar");
        let http = reqwest::Client::new();
        let base = format!("http://{addr}");
        let v = ensure_mod(&http, &base, &public, "1.8.9", &dest)
            .await
            .unwrap();
        assert_eq!(v, "1.0.0");
        assert_eq!(std::fs::read(&dest).unwrap(), b"jar");
        assert!(matches!(
            ensure_mod(&http, &base, &public, "1.20.1", &dest).await,
            Err(ReleaseError::NoMod(_))
        ));
    }
}
