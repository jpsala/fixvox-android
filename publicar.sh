#!/usr/bin/env bash
# ./publicar.sh "Qué cambió"   Compila, firma, etiqueta y publica la versión de app/build.gradle.kts.
set -euo pipefail
cd "$(dirname "$0")"
HUELLA=9584856daffebbd8ecbe9bcb1b12b4e19efb23d1f9954e3babb17d6f91d4a4c7
NOTAS=${1:?Falta contar qué cambió}
[[ -z $(git status --porcelain) ]] || { echo "Hay cambios sin commitear."; exit 1; }
V=v$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
N=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)
for I in en-US es-ES; do [[ -s fastlane/metadata/android/$I/changelogs/$N.txt ]] || { echo "Falta contar los cambios en fastlane, $I/changelogs/$N.txt."; exit 1; }; done
git fetch -q origin --tags
! git rev-parse -q --verify "refs/tags/$V" >/dev/null || { echo "$V ya existe: subir versionCode y versionName."; exit 1; }
APK=$(./construir.sh)
if [[ -f local.env ]]; then set -a; source local.env; set +a; fi
"$JAVA_HOME/bin/java" -jar "$ANDROID_HOME/build-tools/36.0.0/lib/apksigner.jar" verify --print-certs "$APK" | grep -q "$HUELLA" || { echo "No tiene la firma oficial."; exit 1; }
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
cp "$APK" "$T/Fixvox.apk"
git push -q origin HEAD:main # Primero GitHub: F-Droid apunta al mismo APK.
gh release create "$V" "$T/Fixvox.apk" --target "$(git rev-parse HEAD)" --title "Fixvox ${V#v}" --notes "$NOTAS"
curl -fsSL --retry 5 --retry-all-errors -o "$T/bajado.apk" https://github.com/jpsala/fixvox-android/releases/latest/download/Fixvox.apk
cmp "$T/Fixvox.apk" "$T/bajado.apk" && echo "Publicada $V; la descarga pública coincide."
./fdroid/actualizar.sh "$T/bajado.apk"
