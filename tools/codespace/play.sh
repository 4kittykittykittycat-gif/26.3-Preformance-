#!/usr/bin/env bash
# Builds the Java browser build (Fast) in this Codespace and serves it on port 8080. The first run
# takes a while (download, decompile, about 30 minutes of compile); later runs reuse it. The build
# stays in this Codespace: never publish it, and keep port 8080 private (the Codespace's default).
set -euo pipefail
cd "$(dirname "$0")/../.."
command -v glslangValidator >/dev/null || { sudo apt-get update -q && sudo apt-get install -y --no-install-recommends glslang-tools; } || echo "No glslang: shaders aren't validated"
[ -d work/client/.git ] || ./chromium setup
[ -d node_modules ] || npm ci
./chromium assets
if [ ! -f app-web/build/teavm-fast/chromium.wasm ]; then
  # The compile's heap: 20 GB, or what this machine has less 3 GB.
  total=$(awk '/MemTotal/ {print int($2 / 1048576)}' /proc/meminfo)
  heap=$(( total - 3 < 20 ? total - 3 : 20 ))
  ./gradlew --stop >/dev/null 2>&1 || true
  echo "Compiling with a ${heap} GB heap (this machine has ${total} GB)"
  ./gradlew --no-daemon :app-web:teavm :app-web:teavmMesher -Pteavm.fast -Pteavm.heap=${heap}g
fi
if [ -n "${PLAY_BUILD_ONLY:-}" ]; then
  ./gradlew --no-daemon :app-web:shaders :app-web:pageScripts :app-web:buildManifest -Pteavm.fast
  exit 0
fi
echo "Open the Ports tab and click port 8080 (or wait for the browser tab to open)."
./gradlew :app-web:serve -Pteavm.fast
