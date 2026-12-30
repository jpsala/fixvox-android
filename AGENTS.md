# Fixvox Barra (rama `barra`)

Teclado de una fila para dictar: graba, transcribe con Groq y escribe en el campo. Es una app aparte de Fixvox, que vive en `main`. Las dos ramas no se integran entre sí. No es dueña del Fixvox de Windows ni de su servidor.

**Este repo es público.** No escribir acá claves, rutas privadas, datos de personas o dispositivos ni nombres de otros proyectos.

## Al empezar

- Qué hay, por qué y próximo paso: [estado](docs/tracks/barra.md).
- El código está en `app/src/main/kotlin/dev/jpsala/fixvox/`: `Barra` (teclado, grabación y estados), `Groq`, `Clave` y `Ajustes`.

## Límites

- **Simple por decisión del dueño:** grabar, transcribir, cancelar, reintentar. Sin vocabulario, texto en vivo, mejora del texto ni reglas por app. Un caso especial se agrega sólo cuando aparece usándola.
- Sin accesibilidad ni ventanas flotantes: es su razón de ser. Del campo se mira sólo el texto junto al cursor; no registrarlo.
- Cada persona pone su clave de Groq en la app. Nunca en el repo ni en el APK. Las capturas pueden mostrarla: el teclado sugiere el portapapeles.
- No perder audio: si falla algo queda guardado hasta reintentar o descartar.
- Instalar en un teléfono, usar audio real o publicar una versión requiere pedido.

## Verificar

`./construir.sh` compila la versión de uso; `./construir.sh prueba http://10.0.2.2:8098` la apunta a `prueba/servidor.py`. Compilar no alcanza: probar en emuladores con Android 12 y con 13 o más nuevo. La calidad con voz real se confirma en un teléfono.

## Publicar

Subir `versionCode` y `versionName`, commitear y ejecutar `./publicar.sh "Qué cambió"` desde esta rama. Crea `barra-vX.Y.Z` sin marcarla como última: los enlaces a `latest` son de Fixvox. Después, cambiar el enlace de descarga en el README de `main`. GitHub Actions recompila en Linux y exige un APK idéntico.
