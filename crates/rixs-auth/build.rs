//! Recompila quando o client ID do Azure (variável de build) muda.

fn main() {
    println!("cargo:rerun-if-env-changed=RIXS_MSA_CLIENT_ID");
}
