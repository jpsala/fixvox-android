#!/usr/bin/env bash
# ./fdroid/actualizar.sh Fixvox.apk   Suma un APK ya publicado al repositorio F-Droid de GitHub Pages (rama gh-pages).
set -euo pipefail
APK=$(realpath "$1"); cd "$(dirname "$0")"; AQUI=$PWD
if [[ -f ../local.env ]]; then set -a; source ../local.env; set +a; fi
FIRMA=${FIXVOX_FIRMA_FDROID:-$HOME/.config/fixvox-android/fdroid.properties}
V=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' ../app/build.gradle.kts)
T=$(mktemp -d); trap 'rm -rf "$T"; git -C "$AQUI" worktree prune; git -C "$AQUI" branch -qD gh-pages 2>/dev/null || true' EXIT
# Pages guarda todas las versiones: el índice se rehace con las que ya estaban más ésta.
if git ls-remote --exit-code -q origin gh-pages >/dev/null; then
  git fetch -q origin gh-pages; git worktree add -q --detach "$T/web" FETCH_HEAD
else
  git worktree add -q --detach "$T/web"; git -C "$T/web" checkout -q --orphan gh-pages; git -C "$T/web" rm -rfq .
fi
mkdir -p "$T/web/fdroid/repo" "$T/taller"
cp -r config.yml metadata "$T/taller/"; cp -r "$T/web/fdroid/repo" "$T/taller/repo"
cp "$APK" "$T/taller/repo/fixvox-$V.apk"
# Directo en el repositorio: desde metadata/ la herramienta falla en Windows.
G="$T/taller/repo/dev.jpsala.fixvox.android/en-US"; mkdir -p "$G"; cp -r ../fastlane/metadata/android/en-US/images/* "$G/"
cp icono.png "$T/taller/icono.png"
( umask 077
  A=$(sed -n 's/^archivo=//p' "$FIRMA"); C=$(sed -n 's/^clave=//p' "$FIRMA")
  S="$ANDROID_HOME/build-tools/36.0.0/apksigner"; [[ -f $S.bat ]] && S=$S.bat
  printf 'apksigner: "%s"\n' "$S" >> "$T/taller/config.yml"
  printf '\nrepo_icon: icono.png\nkeystore: "%s"\nkeystorepass: "%s"\nkeypass: "%s"\nsdk_path: "%s"\n' "$A" "$C" "$C" "$ANDROID_HOME" >> "$T/taller/config.yml" )
export PATH="$(cygpath -u "$JAVA_HOME" 2>/dev/null || echo "$JAVA_HOME")/bin:$PATH" PYTHONUTF8=1
(cd "$T/taller" && "${FDROID:-fdroid}" update --pretty)
grep -q "\"versionCode\": $V" "$T/taller/repo/index-v2.json"
rm -rf "$T/web/fdroid/repo"; cp -r "$T/taller/repo" "$T/web/fdroid/repo"; rm -rf "$T/web/fdroid/repo/status"
echo '* -text' > "$T/web/.gitattributes" # El índice va firmado: ni un byte distinto.
touch "$T/web/.nojekyll"; cp pagina.html "$T/web/index.html"
cd "$T/web"
! grep -rqF "$(sed -n 's/^clave=//p' "$FIRMA")" . || { echo "La clave quedó en la web: no se publica."; exit 1; }
git add -A; git commit -qm "Repositorio F-Droid: versión $V"
if [[ ${2:-} == ensayo ]]; then rm -rf "$3"; cp -r "$T/web" "$3"; echo "Ensayo en $3"; exit; fi
git push -q origin HEAD:gh-pages; echo "F-Droid: versión $V subida."
