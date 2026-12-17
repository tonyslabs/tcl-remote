#!/usr/bin/env bash
# Compila Agent.java -> agent.dex (assets de la app). Requiere JDK y Android SDK (android.jar + d8).
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_SDK_ROOT:?define ANDROID_SDK_ROOT con la ruta de tu Android SDK}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
JAR=$SDK/platforms/android-35/android.jar
rm -rf out && mkdir -p out/classes
javac --release 8 -cp "$JAR" -d out/classes src/Agent.java 2>&1 | grep -v "^warning\|^Note" || true
"$BT/d8" --release --min-api 26 --output out out/classes/*.class
cp out/classes.dex ../app/src/main/assets/agent.dex
ls -la ../app/src/main/assets/agent.dex
