#!/usr/bin/env bash
# Necesita JDK 21 y el SDK de Android 36 (JAVA_HOME y ANDROID_HOME, del entorno o de un local.env sin versionar).
#   ./construir.sh                                 APK de uso
#   ./construir.sh prueba http://10.0.2.2:8098     APK contra prueba/servidor.py
set -euo pipefail
cd "$(dirname "$0")"
if [[ -f local.env ]]; then set -a; source local.env; set +a; fi
if [[ ${1:-} == prueba ]]; then ./gradlew -q --console=plain :app:assembleDebug "-Pservidor=$2"; echo app/build/outputs/apk/debug/app-debug.apk
else ./gradlew -q --console=plain :app:assembleRelease; echo app/build/outputs/apk/release/app-release.apk; fi
