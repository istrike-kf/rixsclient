#!/usr/bin/env bash
# Compila o mod do Rixs Client e copia para a pasta de dados do launcher (desenvolvimento).
set -euo pipefail
cd "$(dirname "$0")/../client"
./gradlew :mc-1.8.9:build -q
DATA="${RIXS_DATA_DIR:-$HOME/.local/share/rixsclient}"
mkdir -p "$DATA/rixsclient/builds"
cp versions/1.8.9/build/libs/rixsclient-1.8.9-*[0-9].jar "$DATA/rixsclient/builds/rixsclient-1.8.9.jar"
echo "Mod copiado para $DATA/rixsclient/builds/"
