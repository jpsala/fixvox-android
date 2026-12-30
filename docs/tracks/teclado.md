---
title: Prueba de teclado oculto y barra
status: active
next: "Usar las dos opciones en un teléfono y decidir cuál queda; antes de publicar, sacar la otra o justificar ambas."
---

# Prueba: dictar sin que el teclado ocupe lugar

Rama local `prueba-teclado`, sin publicar. Versión `0.5.0-prueba` con el mismo `versionCode` que la 0.4.0, para que la próxima publicada la reemplace.

El botón ⌨ junto al micrófono ofrece **Ocultar** (el servicio pide esconder el teclado) o **Barra** (`Barra`, un teclado propio de una fila: volver, deshacer dictado, micrófono, borrar, Enter). La barra se activa una vez en los ajustes de Android.

- La elección vale para ese campo: al salir, en una contraseña o si Android reinicia la app, vuelve el teclado de siempre.
- Con la barra se escribe directo en el campo, sin portapapeles, también en Android 12.
- Deshacer sólo borra si el dictado sigue justo antes del cursor.
- Android 13+: tras mostrar de nuevo el teclado hay que tocar el campo; no se puede pedir por la persona.
- Ya pasaba antes: en Chrome 91, dictar en un editor rico vacío deja el cursor al principio. Con la barra no.

Verificado en emuladores Android 12 y 15 con Groq simulado: ambas opciones, error y reintento, contraseña, salir de la app y matar el proceso con el teclado oculto o la barra puesta. Chrome, sólo en Android 12. Falta un teléfono real.
