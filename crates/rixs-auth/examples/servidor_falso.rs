//! Sobe o servidor falso da Microsoft/Xbox/Minecraft para testar o login sem client ID.
//!
//! cargo run -p rixs-auth --features testing --example servidor_falso
//!
//! Depois, em outro terminal, use as variáveis que ele mostrar com o launcher ou a CLI.

use rixs_auth::testing::{FakeMicrosoft, Scenario};

#[tokio::main]
async fn main() {
    let fake = FakeMicrosoft::start(Scenario::default()).await;
    let e = fake.endpoints();
    println!("Servidor falso rodando. Use estas variáveis:");
    println!("  RIXS_MSA_CLIENT_ID=00000000-0000-4000-8000-0000000000ab");
    println!("  RIXS_AUTH_OAUTH_URL={}", e.oauth);
    println!("  RIXS_AUTH_XBOX_URL={}", e.xbox_user);
    println!("  RIXS_AUTH_XSTS_URL={}", e.xsts);
    println!("  RIXS_AUTH_MINECRAFT_URL={}", e.minecraft);
    println!("Ctrl+C para sair.");
    let _ = tokio::signal::ctrl_c().await;
}
