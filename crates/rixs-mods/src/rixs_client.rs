//! Versão do perfil Rixs Client: Minecraft 1.8.9 pelo LaunchWrapper, com o OptiFine e o mod do
//! Rixs Client (que traz o Mixin). Os dois rodam juntos: o OptiFine carrega primeiro e os Mixins do
//! Rixs são aplicados por cima.

use crate::ModsError;
use rixs_core::fsutil::write_atomic;
use rixs_core::paths::DataDirs;
use std::path::Path;

pub const MINECRAFT_VERSION: &str = "1.8.9";

/// Argumentos padrão da 1.8.9 (os mesmos do JSON oficial).
const BASE_ARGUMENTS: &str = "--username ${auth_player_name} --version ${version_name} \
--gameDir ${game_directory} --assetsDir ${assets_root} --assetIndex ${assets_index_name} \
--uuid ${auth_uuid} --accessToken ${auth_access_token} --userProperties ${user_properties} \
--userType ${user_type}";

/// Id da versão: `1.8.9-rixs` ou `1.8.9-rixs-optifine-HD_U_M5`.
#[must_use]
pub fn version_id(optifine: Option<&str>) -> String {
    match optifine {
        Some(v) => format!("{MINECRAFT_VERSION}-rixs-optifine-{v}"),
        None => format!("{MINECRAFT_VERSION}-rixs"),
    }
}

/// Monta o JSON da versão.
#[must_use]
pub fn version_json(id: &str, mod_library: &str, optifine: Option<&str>) -> serde_json::Value {
    let mut libraries = vec![serde_json::json!({ "name": mod_library })];
    let mut args = BASE_ARGUMENTS.to_owned();
    if let Some(v) = optifine {
        libraries.push(serde_json::json!({ "name": crate::optifine::library_name(v) }));
        // O OptiFine precisa vir antes: o Mixin aplica as mudanças do Rixs por cima dele.
        args.push_str(" --tweakClass optifine.OptiFineTweaker");
    } else {
        // Sem OptiFine, o tweaker do Rixs é o principal (devolve os argumentos ao jogo).
        args.push_str(" --tweakClass dev.rixsclient.mc189.tweak.RixsTweaker");
    }
    libraries.push(serde_json::json!({ "name": "net.minecraft:launchwrapper:1.12" }));
    args.push_str(
        " --tweakClass org.spongepowered.asm.launch.MixinTweaker --mixin rixsclient.mixins.json",
    );
    serde_json::json!({
        "id": id,
        "inheritsFrom": MINECRAFT_VERSION,
        "type": "release",
        "mainClass": "net.minecraft.launchwrapper.Launch",
        "minecraftArguments": args,
        "libraries": libraries,
    })
}

/// Copia o jar do mod para a pasta de bibliotecas (o nome muda a cada build) e grava o JSON.
/// Com `optifine`, o OptiFine já precisa estar preparado ([`crate::optifine::install`]).
///
/// # Errors
/// Jar do mod ou do OptiFine ausente, ou erro de disco.
pub fn ensure_installed(
    dirs: &DataDirs,
    mod_jar: &Path,
    optifine: Option<&str>,
) -> Result<String, ModsError> {
    let bytes = std::fs::read(mod_jar)
        .map_err(|_| ModsError::Invalid("o mod do Rixs Client não foi encontrado".into()))?;
    let hash = rixs_core::fsutil::sha1_bytes(&bytes);
    let name = format!("dev.rixsclient:rixsclient-mc189:{}", &hash[..12]);
    let coord = rixs_core::maven::MavenCoord::parse(&name)
        .ok_or_else(|| ModsError::Invalid("versão do mod inválida".into()))?;
    let lib = dirs.libraries().join(coord.path());
    if !lib.is_file() {
        if let Some(p) = lib.parent() {
            std::fs::create_dir_all(p)?;
        }
        write_atomic(&lib, &bytes)?;
    }
    if let Some(v) = optifine {
        let of = crate::optifine::library_name(v);
        let of = rixs_core::maven::MavenCoord::parse(&of)
            .ok_or_else(|| ModsError::Invalid("versão do OptiFine inválida".into()))?;
        if !dirs.libraries().join(of.path()).is_file() {
            return Err(ModsError::Invalid(
                "o OptiFine deste perfil não está preparado. Instale de novo no editor do perfil"
                    .into(),
            ));
        }
    }
    let id = version_id(optifine);
    let json = version_json(&id, &name, optifine);
    write_atomic(
        &dirs.version_json(&id),
        serde_json::to_string_pretty(&json)
            .map_err(|_| ModsError::Json("Rixs Client"))?
            .as_bytes(),
    )?;
    Ok(id)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn optifine_tweaker_comes_before_mixin() {
        let j = version_json("x", "dev.rixsclient:rixsclient-mc189:abc", Some("HD_U_M5"));
        let args = j["minecraftArguments"].as_str().unwrap();
        let of = args.find("optifine.OptiFineTweaker").unwrap();
        let mx = args.find("MixinTweaker").unwrap();
        assert!(of < mx);
        assert_eq!(j["mainClass"], "net.minecraft.launchwrapper.Launch");
        assert_eq!(j["libraries"].as_array().unwrap().len(), 3);
        let plain = version_json("y", "dev.rixsclient:rixsclient-mc189:abc", None);
        let plain_args = plain["minecraftArguments"].as_str().unwrap();
        assert!(!plain_args.contains("OptiFine"));
        assert!(plain_args.find("RixsTweaker").unwrap() < plain_args.find("MixinTweaker").unwrap());
    }

    #[test]
    fn installs_mod_library_and_json() {
        let dir = tempfile::tempdir().unwrap();
        let dirs = DataDirs::new(dir.path().to_path_buf());
        let jar = dir.path().join("mod.jar");
        std::fs::write(&jar, b"jar").unwrap();
        let id = ensure_installed(&dirs, &jar, None).unwrap();
        assert_eq!(id, "1.8.9-rixs");
        assert!(dirs.version_json(&id).is_file());
        assert!(ensure_installed(&dirs, &jar, Some("HD_U_M5")).is_err());
    }
}
