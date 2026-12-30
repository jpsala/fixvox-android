---
title: Prueba de la barra en lugar del teclado
status: active
next: "Usarla en un teléfono; con pedido del dueño, integrar a main y publicar."
---

# Prueba: dictar sin que el teclado ocupe lugar

Rama local `prueba-teclado`, sin publicar. Versión `0.5.0-prueba` con el mismo `versionCode` que la 0.4.0, para que la próxima publicada la reemplace.

Mantener apretado el micrófono cambia el teclado por `Barra`, un teclado propio de una fila: volver, deshacer dictado, micrófono, borrar, Enter. Mantenerlo de nuevo, o el botón ⌨ de la barra, vuelve. Se activa una vez en los ajustes de Android.

- La elección vale para ese campo: al salir, en una contraseña o si Android reinicia la app, vuelve el teclado de siempre.
- Con la barra se escribe directo en el campo, sin portapapeles, también en Android 12.
- Deshacer sólo borra si el dictado sigue justo antes del cursor.
- Descartado: un segundo botón ⌨ junto al micrófono, por invasivo, y con él la opción de sólo ocultar el teclado. Funcionaba; está en el commit 91fac61.
- Ya pasaba antes: en Chrome 91, dictar en un editor rico vacío deja el cursor al principio. Con la barra no.

Verificado en emuladores Android 12 y 15 con Groq simulado: poner y sacar la barra, también grabando; toque corto, arrastre, contraseña, salir de la app y matar el proceso con la barra puesta. Chrome, sólo en Android 12. Falta un teléfono real.
