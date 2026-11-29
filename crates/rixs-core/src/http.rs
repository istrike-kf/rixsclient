//! Cliente HTTP compartilhado (HTTPS, `User-Agent` do produto, tempos limite).

use std::time::Duration;

/// Cria o cliente HTTP do launcher.
///
/// # Panics
/// Só se a configuração TLS do sistema estiver quebrada.
#[must_use]
pub fn client() -> reqwest::Client {
    reqwest::Client::builder()
        .user_agent(crate::brand::user_agent())
        .connect_timeout(Duration::from_secs(15))
        .read_timeout(Duration::from_secs(60))
        .pool_max_idle_per_host(16)
        .build()
        .expect("cliente HTTP")
}
