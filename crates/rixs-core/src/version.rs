//! JSON de versão do Minecraft (formato da Mojang, também usado pelos loaders).

use crate::rules::Rule;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, HashSet};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct VersionJson {
    pub id: String,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub inherits_from: Option<String>,
    /// Versão cujo `.jar` é usado (preenchido ao resolver a herança).
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub jar: Option<String>,
    #[serde(default, rename = "type", skip_serializing_if = "Option::is_none")]
    pub kind: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub main_class: Option<String>,
    /// Formato antigo (até a 1.12.2): uma string só com os argumentos do jogo.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub minecraft_arguments: Option<String>,
    /// Formato novo (1.13+): argumentos do jogo e da JVM com regras.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub arguments: Option<Arguments>,
    #[serde(default)]
    pub libraries: Vec<Library>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub asset_index: Option<AssetIndexRef>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub assets: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub downloads: Option<VersionDownloads>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub java_version: Option<JavaVersion>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub logging: Option<Logging>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub release_time: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Arguments {
    #[serde(default)]
    pub game: Vec<Argument>,
    #[serde(default)]
    pub jvm: Vec<Argument>,
}

/// Um argumento: texto simples ou um ou mais textos condicionados a regras.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(untagged)]
pub enum Argument {
    Plain(String),
    Conditional { rules: Vec<Rule>, value: ArgValue },
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(untagged)]
pub enum ArgValue {
    One(String),
    Many(Vec<String>),
}

impl ArgValue {
    #[must_use]
    pub fn values(&self) -> Vec<&str> {
        match self {
            Self::One(s) => vec![s.as_str()],
            Self::Many(v) => v.iter().map(String::as_str).collect(),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Library {
    pub name: String,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub downloads: Option<LibraryDownloads>,
    /// Repositório Maven base (usado por Fabric, Quilt...). Sem ele: libraries.minecraft.net.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub url: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub sha1: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub size: Option<u64>,
    /// Formato antigo de natives: sistema → classificador.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub natives: Option<BTreeMap<String, String>>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub extract: Option<Extract>,
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub rules: Vec<Rule>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct LibraryDownloads {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub artifact: Option<Artifact>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub classifiers: Option<BTreeMap<String, Artifact>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Artifact {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub path: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub sha1: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub size: Option<u64>,
    #[serde(default)]
    pub url: String,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Extract {
    #[serde(default)]
    pub exclude: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AssetIndexRef {
    pub id: String,
    pub sha1: String,
    pub size: u64,
    #[serde(default)]
    pub total_size: Option<u64>,
    pub url: String,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct VersionDownloads {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub client: Option<Download>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Download {
    pub sha1: String,
    pub size: u64,
    pub url: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct JavaVersion {
    pub component: String,
    pub major_version: u32,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Logging {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub client: Option<LoggingClient>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct LoggingClient {
    pub argument: String,
    pub file: LoggingFile,
    #[serde(rename = "type")]
    pub kind: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct LoggingFile {
    pub id: String,
    pub sha1: String,
    pub size: u64,
    pub url: String,
}

/// Erros ao resolver a herança (`inheritsFrom`).
#[derive(Debug, thiserror::Error)]
pub enum ResolveError {
    #[error("a versão {0} herda dela mesma (ciclo em inheritsFrom)")]
    Cycle(String),
    #[error("não foi possível carregar a versão {id}: {source}")]
    Load {
        id: String,
        #[source]
        source: Box<dyn std::error::Error + Send + Sync>,
    },
}

impl VersionJson {
    /// Lê um JSON de versão.
    ///
    /// # Errors
    /// Se o texto não for um JSON de versão válido.
    pub fn from_json(text: &str) -> serde_json::Result<Self> {
        serde_json::from_str(text)
    }

    /// Junta esta versão (filha, por exemplo o Fabric) com a versão de onde ela herda.
    #[must_use]
    pub fn merge_onto(self, parent: Self) -> Self {
        let identity = |lib: &Library| {
            crate::maven::MavenCoord::parse(&lib.name)
                .map_or_else(|| lib.name.clone(), |c| c.identity())
        };
        // Uma biblioteca do filho (ex.: LWJGL corrigido do Legacy Fabric) substitui todas as
        // do pai com o mesmo grupo:artefato, quaisquer que sejam as regras delas.
        let overridden: HashSet<String> = self.libraries.iter().map(identity).collect();
        let parent_libs = parent
            .libraries
            .into_iter()
            .filter(|l| !overridden.contains(&identity(l)));
        let mut seen = HashSet::new();
        let mut libraries = Vec::with_capacity(self.libraries.len());
        for lib in self.libraries.into_iter().chain(parent_libs) {
            let key = crate::maven::MavenCoord::parse(&lib.name)
                .map_or_else(|| lib.name.clone(), |c| c.identity());
            // Bibliotecas com regras diferentes por sistema podem repetir o nome (natives antigos).
            let key = format!("{key}|{:?}", lib.rules);
            if seen.insert(key) {
                libraries.push(lib);
            }
        }
        let arguments = match (parent.arguments, self.arguments) {
            (None, None) => None,
            (Some(a), None) | (None, Some(a)) => Some(a),
            (Some(mut p), Some(c)) => {
                p.game.extend(c.game);
                p.jvm.extend(c.jvm);
                Some(p)
            }
        };
        Self {
            id: self.id,
            inherits_from: None,
            jar: self.jar.or(parent.jar).or(Some(parent.id)),
            kind: self.kind.or(parent.kind),
            main_class: self.main_class.or(parent.main_class),
            minecraft_arguments: self.minecraft_arguments.or(parent.minecraft_arguments),
            arguments,
            libraries,
            asset_index: self.asset_index.or(parent.asset_index),
            assets: self.assets.or(parent.assets),
            downloads: self.downloads.or(parent.downloads),
            java_version: self.java_version.or(parent.java_version),
            logging: self.logging.or(parent.logging),
            release_time: self.release_time.or(parent.release_time),
        }
    }

    /// Resolve toda a cadeia de `inheritsFrom` usando `load` para buscar cada versão pelo id.
    ///
    /// # Errors
    /// Se houver ciclo ou se `load` falhar.
    pub fn resolve<F, E>(self, mut load: F) -> Result<Self, ResolveError>
    where
        F: FnMut(&str) -> Result<Self, E>,
        E: std::error::Error + Send + Sync + 'static,
    {
        let mut current = self;
        let mut visited = HashSet::from([current.id.clone()]);
        while let Some(parent_id) = current.inherits_from.clone() {
            if !visited.insert(parent_id.clone()) {
                return Err(ResolveError::Cycle(parent_id));
            }
            let parent = load(&parent_id).map_err(|e| ResolveError::Load {
                id: parent_id.clone(),
                source: Box::new(e),
            })?;
            let grand = parent.inherits_from.clone();
            current = current.merge_onto(parent);
            current.inherits_from = grand;
        }
        if current.jar.is_none() {
            current.jar = Some(current.id.clone());
        }
        Ok(current)
    }

    /// Id da versão cujo `.jar` é usado.
    #[must_use]
    pub fn jar_id(&self) -> &str {
        self.jar.as_deref().unwrap_or(&self.id)
    }
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;

    pub(crate) fn fixture(id: &str) -> VersionJson {
        let path = format!(
            "{}/tests/fixtures/versions/{id}.json",
            env!("CARGO_MANIFEST_DIR")
        );
        VersionJson::from_json(&std::fs::read_to_string(path).unwrap()).unwrap()
    }

    #[test]
    fn parses_every_fixture() {
        for id in [
            "1.7.10", "1.8.9", "1.12.2", "1.16.5", "1.20.1", "1.21.1", "1.21.11", "26.3",
        ] {
            let v = fixture(id);
            assert_eq!(v.id, id);
            assert!(v.main_class.is_some(), "{id} sem mainClass");
            assert!(!v.libraries.is_empty(), "{id} sem bibliotecas");
            assert!(v.java_version.is_some(), "{id} sem javaVersion");
            assert!(
                v.downloads
                    .as_ref()
                    .and_then(|d| d.client.as_ref())
                    .is_some()
            );
        }
    }

    #[test]
    fn legacy_and_modern_argument_formats() {
        assert!(fixture("1.8.9").minecraft_arguments.is_some());
        assert!(fixture("1.8.9").arguments.is_none());
        let modern = fixture("1.21.11");
        assert!(modern.minecraft_arguments.is_none());
        let args = modern.arguments.unwrap();
        assert!(
            args.game
                .iter()
                .any(|a| matches!(a, Argument::Conditional { .. }))
        );
        assert!(args.jvm.iter().any(|a| matches!(a, Argument::Plain(_))));
    }

    #[derive(Debug, thiserror::Error)]
    #[error("não encontrada")]
    struct NotFound;

    #[test]
    fn resolves_fabric_inheritance() {
        let fabric = fixture("fabric-loader-1.21.11");
        assert_eq!(fabric.inherits_from.as_deref(), Some("1.21.11"));
        let resolved = fabric
            .resolve(|id| {
                if id == "1.21.11" {
                    Ok(fixture(id))
                } else {
                    Err(NotFound)
                }
            })
            .unwrap();
        assert!(resolved.id.starts_with("fabric-loader-"));
        assert_eq!(resolved.jar_id(), "1.21.11");
        assert_eq!(
            resolved.main_class.as_deref(),
            Some("net.fabricmc.loader.impl.launch.knot.KnotClient")
        );
        assert!(resolved.asset_index.is_some());
        // Bibliotecas do Fabric vêm antes das do jogo.
        assert!(resolved.libraries[0].url.is_some());
        assert!(
            resolved
                .libraries
                .iter()
                .any(|l| l.name.starts_with("net.fabricmc:fabric-loader"))
        );
        assert!(
            resolved
                .libraries
                .iter()
                .any(|l| l.name.starts_with("org.lwjgl:lwjgl:"))
        );
        // Argumentos da JVM do pai e do filho juntos.
        let jvm = &resolved.arguments.unwrap().jvm;
        assert!(
            jvm.iter()
                .any(|a| matches!(a, Argument::Plain(s) if s.contains("FabricMcEmu")))
        );
        assert!(
            jvm.iter()
                .any(|a| matches!(a, Argument::Plain(s) if s == "-cp"))
        );
    }

    #[test]
    fn legacy_fabric_replaces_lwjgl() {
        let v = fixture("legacy-fabric-loader-1.8.9").merge_onto(fixture("1.8.9"));
        let lwjgl: Vec<&str> = v
            .libraries
            .iter()
            .map(|l| l.name.as_str())
            .filter(|n| n.starts_with("org.lwjgl.lwjgl:"))
            .collect();
        assert_eq!(
            lwjgl,
            [
                "org.lwjgl.lwjgl:lwjgl:2.9.4+legacyfabric.17",
                "org.lwjgl.lwjgl:lwjgl_util:2.9.4+legacyfabric.17",
                "org.lwjgl.lwjgl:lwjgl-platform:2.9.4+legacyfabric.17"
            ]
        );
        assert_eq!(v.jar_id(), "1.8.9");
        assert!(
            v.libraries
                .iter()
                .any(|l| l.name.starts_with("net.legacyfabric:intermediary"))
        );
        // Bibliotecas do jogo que o loader não troca continuam lá.
        assert!(
            v.libraries
                .iter()
                .any(|l| l.name.starts_with("com.paulscode:librarylwjglopenal"))
        );
    }

    #[test]
    fn detects_inheritance_cycle() {
        let a = VersionJson {
            id: "a".into(),
            inherits_from: Some("b".into()),
            ..Default::default()
        };
        let err = a
            .resolve(|id| -> Result<VersionJson, NotFound> {
                Ok(VersionJson {
                    id: id.into(),
                    inherits_from: Some(if id == "b" { "a" } else { "b" }.into()),
                    ..Default::default()
                })
            })
            .unwrap_err();
        assert!(matches!(err, ResolveError::Cycle(_)));
    }
}
