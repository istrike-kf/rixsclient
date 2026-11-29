//! Conteúdo do Rixs Launcher: mod loaders, Modrinth e CurseForge (Fase 4).

/// Mod loaders suportados pelos perfis.
#[derive(Debug, Clone, Copy, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Loader {
    Vanilla,
    Fabric,
    LegacyFabric,
    Quilt,
    Forge,
    NeoForge,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn loader_serializes_kebab_case() {
        assert_eq!(
            serde_json::to_string(&Loader::LegacyFabric).unwrap(),
            "\"legacy-fabric\""
        );
        assert_eq!(
            serde_json::to_string(&Loader::NeoForge).unwrap(),
            "\"neo-forge\""
        );
    }
}
