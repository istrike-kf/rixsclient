//! Protocolo local entre o launcher e o client dentro do jogo.
//!
//! O esquema oficial fica em `shared/ipc-schema/` e é a fonte da verdade para
//! Rust, TypeScript e Java. A conexão (named pipe / Unix socket) chega na Fase 6.

/// Versão atual do protocolo IPC. Deve bater com `shared/ipc-schema/ipc.schema.json`.
pub const PROTOCOL_VERSION: u32 = 1;

/// Variável de ambiente com o caminho do socket local.
pub const ENV_IPC_PATH: &str = "RIXSCLIENT_IPC_PATH";
/// Variável de ambiente com o segredo de uso único.
pub const ENV_IPC_SECRET: &str = "RIXSCLIENT_IPC_SECRET";

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn protocol_version_matches_shared_schema() {
        let schema: serde_json::Value =
            serde_json::from_str(include_str!("../../../shared/ipc-schema/ipc.schema.json"))
                .expect("esquema IPC é JSON válido");
        assert_eq!(
            schema["x-protocolVersion"].as_u64(),
            Some(u64::from(PROTOCOL_VERSION))
        );
    }
}
