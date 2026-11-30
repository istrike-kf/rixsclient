#!/usr/bin/env bash
# Gera o instalador do launcher para o sistema atual, com o mod 1.8.9 dentro.
# Uso: scripts/build-installer.sh   (resultado em target/release/bundle/)
set -euo pipefail
cd "$(dirname "$0")/.."
(cd client && ./gradlew :mc-1.8.9:build --console=plain -q)
cp client/versions/1.8.9/build/libs/rixsclient-1.8.9-*[0-9].jar launcher/src-tauri/resources/rixsclient-1.8.9.jar
cd launcher
pnpm install --frozen-lockfile
pnpm tauri build "$@"
