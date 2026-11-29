//! Identidade do produto, usada em `User-Agent`, argumentos da JVM e textos.

/// Nome do produto exibido ao usuário.
pub const PRODUCT_NAME: &str = "Rixs Client";
/// Nome do launcher exibido ao usuário.
pub const LAUNCHER_NAME: &str = "Rixs Launcher";
/// Identificador técnico (pastas, deep links, `minecraft.launcher.brand`).
pub const BRAND_ID: &str = "RixsClient";
/// Esquema de deep link (`rixsclient://join?server=...`).
pub const DEEP_LINK_SCHEME: &str = "rixsclient";

/// `User-Agent` usado em todas as requisições HTTP (exigido pela API do Modrinth).
pub fn user_agent() -> String {
    format!(
        "{BRAND_ID}/{} (+https://github.com/rixs-client/rixs-client)",
        crate::VERSION
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn user_agent_identifies_product() {
        let ua = user_agent();
        assert!(ua.starts_with("RixsClient/"));
        assert!(ua.contains(crate::VERSION));
    }
}
