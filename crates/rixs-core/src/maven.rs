//! Coordenadas Maven (`grupo:artefato:versão[:classificador][@extensão]`).

use std::fmt;

#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub struct MavenCoord {
    pub group: String,
    pub artifact: String,
    pub version: String,
    pub classifier: Option<String>,
    pub extension: String,
}

impl MavenCoord {
    /// Lê uma coordenada. Devolve `None` se o formato estiver errado.
    #[must_use]
    pub fn parse(coord: &str) -> Option<Self> {
        let (main, extension) = match coord.split_once('@') {
            Some((m, e)) => (m, e.to_owned()),
            None => (coord, "jar".to_owned()),
        };
        let mut parts = main.split(':');
        let group = parts.next().filter(|s| !s.is_empty())?.to_owned();
        let artifact = parts.next().filter(|s| !s.is_empty())?.to_owned();
        let version = parts.next().filter(|s| !s.is_empty())?.to_owned();
        let classifier = parts.next().map(str::to_owned);
        if parts.next().is_some() {
            return None;
        }
        Some(Self {
            group,
            artifact,
            version,
            classifier,
            extension,
        })
    }

    /// Caminho relativo dentro de um repositório Maven (sempre com `/`).
    #[must_use]
    pub fn path(&self) -> String {
        let classifier = self
            .classifier
            .as_ref()
            .map(|c| format!("-{c}"))
            .unwrap_or_default();
        format!(
            "{}/{}/{}/{}-{}{}.{}",
            self.group.replace('.', "/"),
            self.artifact,
            self.version,
            self.artifact,
            self.version,
            classifier,
            self.extension
        )
    }

    /// Mesma biblioteca com outro classificador.
    #[must_use]
    pub fn with_classifier(&self, classifier: &str) -> Self {
        Self {
            classifier: Some(classifier.to_owned()),
            ..self.clone()
        }
    }

    /// Chave usada para não repetir a mesma biblioteca em versões diferentes
    /// (`grupo:artefato[:classificador]`).
    #[must_use]
    pub fn identity(&self) -> String {
        match &self.classifier {
            Some(c) => format!("{}:{}:{c}", self.group, self.artifact),
            None => format!("{}:{}", self.group, self.artifact),
        }
    }
}

impl fmt::Display for MavenCoord {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{}:{}:{}", self.group, self.artifact, self.version)?;
        if let Some(c) = &self.classifier {
            write!(f, ":{c}")?;
        }
        if self.extension != "jar" {
            write!(f, "@{}", self.extension)?;
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn simple_path() {
        let c = MavenCoord::parse("org.lwjgl:lwjgl:3.3.3").unwrap();
        assert_eq!(c.path(), "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar");
        assert_eq!(c.identity(), "org.lwjgl:lwjgl");
    }

    #[test]
    fn classifier_and_extension() {
        let c = MavenCoord::parse("org.lwjgl:lwjgl:3.3.3:natives-linux").unwrap();
        assert_eq!(
            c.path(),
            "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux.jar"
        );
        let z = MavenCoord::parse("net.example:thing:1.0@zip").unwrap();
        assert_eq!(z.path(), "net/example/thing/1.0/thing-1.0.zip");
        assert_eq!(z.to_string(), "net.example:thing:1.0@zip");
    }

    #[test]
    fn rejects_bad_coordinates() {
        assert!(MavenCoord::parse("only:two").is_none());
        assert!(MavenCoord::parse("a:b:c:d:e").is_none());
        assert!(MavenCoord::parse("::1").is_none());
    }
}
