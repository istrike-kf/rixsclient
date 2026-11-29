import { invoke, isTauri } from "@tauri-apps/api/core";

/** Informações do núcleo (crate rixs-core), vindas do lado Rust. */
export interface CoreInfo {
  product: string;
  launcher: string;
  coreVersion: string;
  os: string;
  arch: string;
}

/** Busca as informações do núcleo. Fora do Tauri (navegador/testes), devolve `null`. */
export async function fetchCoreInfo(): Promise<CoreInfo | null> {
  if (!isTauri()) return null;
  return invoke<CoreInfo>("core_info");
}
