//! Presets de argumentos da JVM (seção 2.9) com explicação simples.

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "kebab-case")]
pub enum JvmPreset {
    /// G1GC com pausas curtas. Bom para quase todo mundo.
    #[default]
    Balanced,
    /// Menos memória e menos threads de coleta. Para notebook fraco.
    LowEnd,
    /// ZGC geracional (Java 21+). Pausas mínimas em PCs com bastante RAM.
    ModernZgc,
    /// Só os argumentos que o usuário escrever.
    Custom,
}

impl JvmPreset {
    /// Explicação para a interface.
    #[must_use]
    pub const fn description_pt(self) -> &'static str {
        match self {
            Self::Balanced => "Equilibrado: travadinhas curtas e desempenho estável. Recomendado.",
            Self::LowEnd => "PC fraco: usa menos memória e menos processamento em segundo plano.",
            Self::ModernZgc => "Java 21+ moderno: quase sem travadinhas, mas pede mais RAM.",
            Self::Custom => "Personalizado: só os argumentos que você escrever.",
        }
    }

    /// Argumentos do preset para uma versão do Java.
    #[must_use]
    pub fn args(self, java_major: u32) -> Vec<String> {
        let g1_base = [
            "-XX:+UseG1GC",
            "-XX:MaxGCPauseMillis=50",
            "-XX:+ParallelRefProcEnabled",
            "-XX:+UnlockExperimentalVMOptions",
            "-XX:G1NewSizePercent=20",
            "-XX:G1ReservePercent=20",
            "-XX:G1HeapRegionSize=16M",
            "-XX:+DisableExplicitGC",
        ];
        let mut args: Vec<String> = match self {
            Self::Custom => Vec::new(),
            Self::Balanced => {
                let mut a: Vec<String> = g1_base.iter().map(|s| (*s).to_owned()).collect();
                a.push("-XX:+AlwaysPreTouch".into());
                a
            }
            Self::LowEnd => {
                let mut a: Vec<String> = g1_base
                    .iter()
                    .filter(|s| !s.starts_with("-XX:G1HeapRegionSize"))
                    .map(|s| (*s).to_owned())
                    .collect();
                a.push("-XX:ParallelGCThreads=2".into());
                a.push("-XX:ConcGCThreads=1".into());
                a
            }
            Self::ModernZgc if java_major >= 21 => {
                let mut a = vec!["-XX:+UseZGC".to_owned()];
                // A partir do Java 24 o ZGC já é sempre geracional e a opção foi removida.
                if java_major < 24 {
                    a.push("-XX:+ZGenerational".into());
                }
                a
            }
            Self::ModernZgc => return Self::Balanced.args(java_major),
        };
        // Java 8 não conhece estas opções de diagnóstico de versões novas; nada a remover hoje,
        // mas mantemos o filtro num lugar só.
        args.retain(|a| java_major >= 9 || !a.starts_with("-XX:+UseZGC"));
        args
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn presets_have_expected_flags() {
        assert!(
            JvmPreset::Balanced
                .args(8)
                .contains(&"-XX:+UseG1GC".to_owned())
        );
        assert!(
            JvmPreset::Balanced
                .args(21)
                .contains(&"-XX:+AlwaysPreTouch".to_owned())
        );
        assert!(
            !JvmPreset::LowEnd
                .args(21)
                .contains(&"-XX:+AlwaysPreTouch".to_owned())
        );
        assert!(
            JvmPreset::LowEnd
                .args(21)
                .contains(&"-XX:ParallelGCThreads=2".to_owned())
        );
        assert!(JvmPreset::Custom.args(21).is_empty());
    }

    #[test]
    fn zgc_depends_on_java_version() {
        assert_eq!(
            JvmPreset::ModernZgc.args(21),
            vec!["-XX:+UseZGC", "-XX:+ZGenerational"]
        );
        assert_eq!(JvmPreset::ModernZgc.args(25), vec!["-XX:+UseZGC"]);
        assert_eq!(JvmPreset::ModernZgc.args(17), JvmPreset::Balanced.args(17));
    }
}
