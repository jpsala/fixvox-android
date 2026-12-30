#!/usr/bin/env bash
# ./publicar.sh "Qué cambió"   Compila, firma y publica Fixvox Barra (etiqueta barra-vX.Y.Z), sin tocar la «última versión», que es la de Fixvox.
set -euo pipefail
cd "$(dirname "$0")"
HUELLA=9584856daffebbd8ecbe9bcb1b12b4e19efb23d1f9954e3babb17d6f91d4a4c7
NOTAS=${1:?Falta contar qué cambió}
[[ $(git branch --show-current) == barra ]] || { echo "Se publica desde la rama barra."; exit 1; }
[[ -z $(git status --porcelain) ]] || { echo "Hay cambios sin commitear."; exit 1; }
V=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts); E=barra-v$V
git fetch -q origin --tags
! git rev-parse -q --verify "refs/tags/$E" >/dev/null || { echo "$E ya existe: subir versionCode y versionName."; exit 1; }
APK=$(./construir.sh)
if [[ -f local.env ]]; then set -a; source local.env; set +a; fi
"$JAVA_HOME/bin/java" -jar "$ANDROID_HOME/build-tools/36.0.0/lib/apksigner.jar" verify --print-certs "$APK" | grep -q "$HUELLA" || { echo "No tiene la firma oficial."; exit 1; }
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
cp "$APK" "$T/Fixvox-Barra.apk"
git push -q origin HEAD:barra
gh release create "$E" "$T/Fixvox-Barra.apk" --latest=false --target "$(git rev-parse HEAD)" --title "Fixvox Barra $V" --notes "$NOTAS"
curl -fsSL --retry 5 --retry-all-errors -o "$T/bajado.apk" "https://github.com/jpsala/fixvox-android/releases/download/$E/Fixvox-Barra.apk"
cmp "$T/Fixvox-Barra.apk" "$T/bajado.apk" && echo "Publicada $E; la descarga pública coincide. Falta actualizar el enlace en el README de main."
