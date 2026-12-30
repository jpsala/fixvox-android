# Fixvox para Android

App de dictado: un iconito flotante graba, transcribe con Groq y escribe en el campo activo de cualquier app. No es dueña del Fixvox de Windows ni de su servidor.

**Este repo es público.** No escribir acá claves, rutas privadas, datos de personas o dispositivos ni nombres de otros proyectos.

**Son dos apps.** Ésta es Fixvox. Fixvox Barra, sólo teclado y sin accesibilidad, vive en la rama `barra` con sus propias instrucciones y se publica desde ahí; no integrar una rama en la otra. El README de `main` presenta las dos y enlaza cada descarga.

## Al empezar

- Qué hay, por qué y próximo paso: [estado](docs/tracks/primera-version.md).
- El código está en `app/src/main/kotlin/dev/jpsala/fixvox/`: `Dictado` (servicio y estados), `Burbuja` (iconito), `Barra` (teclado de una fila), `Groq`, `Clave` y `Ajustes`.

## Límites

- **Simple por decisión del dueño:** grabar, transcribir, cancelar, reintentar. Sin vocabulario, texto en vivo, mejora del texto ni reglas por app. Un caso especial se agrega sólo cuando aparece usándola.
- Accesibilidad: en Android 13+ el servicio no puede leer la pantalla (`res/xml-v33`). En Android 12 sí, y se usa sólo para hallar el campo activo, pegar y comprobar. No ampliarlo ni registrar contenido.
- Cada persona pone su clave de Groq en la app. Nunca en el repo ni en el APK. Las capturas pueden mostrarla: el teclado sugiere el portapapeles.
- No perder audio: si falla algo queda guardado hasta reintentar o descartar.
- Instalar en un teléfono, usar audio real o publicar una versión requiere pedido.

## Verificar

`./construir.sh` compila la versión de uso; `./construir.sh prueba http://10.0.2.2:8098` la apunta a `prueba/servidor.py`. Compilar no alcanza: probar en emuladores con Android 12 y con 13 o más nuevo, que escriben por caminos distintos. La calidad con voz real se confirma en un teléfono.

## Publicar

Subir `versionCode` y `versionName` en `app/build.gradle.kts`, contar los cambios en `fastlane/metadata/android/{en-US,es-ES}/changelogs/<versionCode>.txt`, commitear y ejecutar `./publicar.sh "Qué cambió"`. Exige la firma oficial, que vive fuera del repo, y comprueba la descarga pública. Después suma ese mismo APK al repositorio F-Droid (`fdroid/actualizar.sh`, rama `gh-pages`, necesita `fdroidserver`). El índice tiene su propia firma, también fuera del repo: si cambia, cada teléfono tiene que volver a agregar el repositorio. `./fdroid/actualizar.sh Fixvox.apk ensayo CARPETA` arma todo sin publicar. Al publicar, GitHub Actions recompila en Linux y exige que el APK sea idéntico: si falla, revisarlo antes de seguir. Catálogo oficial de F-Droid: [preparado, sin enviar](fdroid/oficial/solicitud.md).
