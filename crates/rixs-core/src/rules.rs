//! Regras (`rules`) dos JSONs de versão: decidem se uma biblioteca ou argumento vale nesta máquina.

use crate::platform::Platform;
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum RuleAction {
    Allow,
    Disallow,
}

/// Condição de sistema de uma regra.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct OsRule {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub name: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub arch: Option<String>,
    /// Expressão regular comparada com a versão do sistema.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub version: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Rule {
    pub action: RuleAction,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub os: Option<OsRule>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub features: Option<BTreeMap<String, bool>>,
}

impl Rule {
    fn matches(&self, platform: &Platform) -> bool {
        if let Some(os) = &self.os {
            if let Some(name) = &os.name {
                // Manifestos de launchers antigos às vezes usam "osx-arm64".
                let (base, arch_suffix) = match name.split_once('-') {
                    Some((b, a)) => (b, Some(a)),
                    None => (name.as_str(), None),
                };
                if base != platform.os.rule_name() {
                    return false;
                }
                if let Some(arch) = arch_suffix
                    && !arch_matches(arch, platform)
                {
                    return false;
                }
            }
            if let Some(arch) = &os.arch
                && !arch_matches(arch, platform)
            {
                return false;
            }
            if let Some(pattern) = &os.version {
                let matched = regex::Regex::new(pattern)
                    .map(|re| re.is_match(&platform.os_version))
                    .unwrap_or(false);
                if !matched {
                    return false;
                }
            }
        }
        if let Some(features) = &self.features {
            for (name, wanted) in features {
                if platform.feature(name) != *wanted {
                    return false;
                }
            }
        }
        true
    }
}

fn arch_matches(arch: &str, platform: &Platform) -> bool {
    use crate::platform::Arch;
    match arch {
        "x86" => platform.arch == Arch::X86,
        "x86_64" | "x64" | "amd64" => platform.arch == Arch::X86_64,
        "arm64" | "aarch64" => platform.arch == Arch::Aarch64,
        _ => false,
    }
}

/// Aplica as regras como o launcher oficial: sem regras, vale; com regras, começa
/// negado e a última regra que combinar decide.
#[must_use]
pub fn allowed(rules: &[Rule], platform: &Platform) -> bool {
    if rules.is_empty() {
        return true;
    }
    let mut result = RuleAction::Disallow;
    for rule in rules {
        if rule.matches(platform) {
            result = rule.action;
        }
    }
    result == RuleAction::Allow
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::platform::{Arch, OsName};

    fn rules(json: &str) -> Vec<Rule> {
        serde_json::from_str(json).unwrap()
    }

    #[test]
    fn empty_rules_allow() {
        assert!(allowed(&[], &Platform::new(OsName::Linux, Arch::X86_64)));
    }

    #[test]
    fn allow_all_except_osx() {
        let r = rules(r#"[{"action":"allow"},{"action":"disallow","os":{"name":"osx"}}]"#);
        assert!(allowed(&r, &Platform::new(OsName::Linux, Arch::X86_64)));
        assert!(allowed(&r, &Platform::new(OsName::Windows, Arch::X86_64)));
        assert!(!allowed(&r, &Platform::new(OsName::Osx, Arch::Aarch64)));
    }

    #[test]
    fn only_on_osx() {
        let r = rules(r#"[{"action":"allow","os":{"name":"osx"}}]"#);
        assert!(allowed(&r, &Platform::new(OsName::Osx, Arch::X86_64)));
        assert!(!allowed(&r, &Platform::new(OsName::Linux, Arch::X86_64)));
    }

    #[test]
    fn arch_rule() {
        let r = rules(r#"[{"action":"allow","os":{"arch":"x86"}}]"#);
        assert!(allowed(&r, &Platform::new(OsName::Windows, Arch::X86)));
        assert!(!allowed(&r, &Platform::new(OsName::Windows, Arch::X86_64)));
    }

    #[test]
    fn os_version_regex() {
        let r = rules(r#"[{"action":"allow","os":{"name":"windows","version":"^10\\."}}]"#);
        let mut p = Platform::new(OsName::Windows, Arch::X86_64);
        p.os_version = "10.0".into();
        assert!(allowed(&r, &p));
        p.os_version = "6.1".into();
        assert!(!allowed(&r, &p));
    }

    #[test]
    fn features() {
        let r = rules(r#"[{"action":"allow","features":{"has_custom_resolution":true}}]"#);
        let p = Platform::new(OsName::Linux, Arch::X86_64);
        assert!(!allowed(&r, &p));
        assert!(allowed(&r, &p.with_feature("has_custom_resolution", true)));
    }

    #[test]
    fn os_name_with_arch_suffix() {
        let r = rules(r#"[{"action":"allow","os":{"name":"osx-arm64"}}]"#);
        assert!(allowed(&r, &Platform::new(OsName::Osx, Arch::Aarch64)));
        assert!(!allowed(&r, &Platform::new(OsName::Osx, Arch::X86_64)));
    }
}
