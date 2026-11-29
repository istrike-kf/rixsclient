//! RAM recomendada para o jogo (seção 2.9): nunca mais da metade da RAM em PCs com 8 GB ou menos.

use serde::Serialize;

/// Informações de hardware para o onboarding e as configurações.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct SystemInfo {
    pub total_ram_mb: u64,
    pub cpu_cores: usize,
    pub cpu_name: String,
    pub os: String,
    pub arch: String,
    pub recommended_ram_mb: u32,
    /// PC fraco: 8 GB ou menos, ou 4 núcleos ou menos.
    pub low_end: bool,
}

/// Lê o hardware da máquina.
#[must_use]
pub fn system_info() -> SystemInfo {
    let mut sys = sysinfo::System::new();
    sys.refresh_memory();
    sys.refresh_cpu_list(sysinfo::CpuRefreshKind::nothing());
    let total_ram_mb = sys.total_memory() / 1_048_576;
    let cpu_cores = sys.cpus().len().max(1);
    let cpu_name = sys
        .cpus()
        .first()
        .map(|c| c.brand().trim().to_owned())
        .unwrap_or_default();
    SystemInfo {
        total_ram_mb,
        cpu_cores,
        cpu_name,
        os: std::env::consts::OS.into(),
        arch: std::env::consts::ARCH.into(),
        recommended_ram_mb: recommended_ram_mb(total_ram_mb, 0),
        low_end: is_low_end(total_ram_mb, cpu_cores),
    }
}

/// PC fraco: até 8 GB de RAM ou até 4 núcleos.
#[must_use]
pub const fn is_low_end(total_ram_mb: u64, cpu_cores: usize) -> bool {
    total_ram_mb <= 8 * 1024 || cpu_cores <= 4
}

/// RAM máxima recomendada (MB) para a 1.8.9: 1,5–2 GB sem mods pesados, um pouco mais com
/// muitos mods. Arredonda para 256 MB.
#[must_use]
pub fn recommended_ram_mb(total_ram_mb: u64, mod_count: usize) -> u32 {
    let wanted: u64 = match mod_count {
        0..=10 => 2048,
        11..=40 => 3072,
        _ => 4096,
    };
    let cap = if total_ram_mb <= 8 * 1024 {
        total_ram_mb / 2
    } else {
        total_ram_mb * 6 / 10
    };
    let value = wanted.min(cap).max(1024);
    u32::try_from(value / 256 * 256).unwrap_or(2048)
}

/// Aviso quando o usuário põe RAM demais (também piora o desempenho).
#[must_use]
pub fn too_much_ram(chosen_mb: u32, total_ram_mb: u64) -> bool {
    let chosen = u64::from(chosen_mb);
    chosen > 6144 || (total_ram_mb <= 8 * 1024 && chosen > total_ram_mb / 2)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn recommendations() {
        assert_eq!(recommended_ram_mb(16 * 1024, 0), 2048);
        assert_eq!(recommended_ram_mb(4 * 1024, 0), 2048);
        assert_eq!(recommended_ram_mb(3 * 1024, 0), 1536);
        assert_eq!(recommended_ram_mb(2 * 1024, 0), 1024);
        assert_eq!(recommended_ram_mb(16 * 1024, 30), 3072);
        assert_eq!(recommended_ram_mb(8 * 1024, 100), 4096);
    }

    #[test]
    fn warnings_and_low_end() {
        assert!(too_much_ram(5000, 8 * 1024));
        assert!(!too_much_ram(2048, 8 * 1024));
        assert!(too_much_ram(8192, 32 * 1024));
        assert!(is_low_end(8 * 1024, 8));
        assert!(!is_low_end(16 * 1024, 8));
    }

    #[test]
    fn reads_this_machine() {
        let info = system_info();
        assert!(info.total_ram_mb > 0);
        assert!(info.cpu_cores >= 1);
        assert!(info.recommended_ram_mb >= 1024);
    }
}
