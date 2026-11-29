//! `rixs`: linha de comando do Rixs Launcher, usada para testes e automação.

use rixs_core::brand;

fn main() {
    println!("{} CLI {}", brand::LAUNCHER_NAME, rixs_core::VERSION);
}
