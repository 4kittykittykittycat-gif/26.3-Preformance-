#!/usr/bin/env bash
# Builds the Java browser build (Fast) in this Codespace and serves it on port 8080. The first run
# takes a while (download, decompile, about 30 minutes of compile); later runs reuse it. The build
# stays in this Codespace: never publish it, and keep port 8080 private (the Codespace's default).
set -euo pipefail
cd "$(dirname "$0")/../.."
command -v glslangValidator >/dev/null || sudo apt-get install -y --no-install-recommends glslang-tools
[ -d work/client/.git ] || ./chromium setup
[ -d node_modules ] || npm ci
./chromium assets
if [ ! -f app-web/build/teavm-fast/chromium.wasm ]; then
  ./gradlew :app-web:teavm :app-web:teavmMesher -Pteavm.fast
fi
echo "Open the Ports tab and click port 8080 (or wait for the browser tab to open)."
./gradlew :app-web:serve -Pteavm.fast
