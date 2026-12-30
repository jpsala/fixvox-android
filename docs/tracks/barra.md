---
title: Fixvox Barra
status: active
next: "Bajar el APK desde el navegador en un teléfono y anotar si Play Protect lo deja instalar."
---

# Fixvox Barra · 0.6.0

App aparte de Fixvox (`dev.jpsala.fixvox.barra`, rama `barra`): un teclado de una fila, sin iconito ni accesibilidad. Se publican las dos.

**Por qué:** accesibilidad es la causa del bloqueo de Play Protect y del servicio que MIUI dejó detenido. Una app que es sólo un teclado no la necesita. El código baja de 1047 a 569 líneas.

**Cómo funciona:** `Barra` graba y transcribe. Queda puesta hasta tocar ⌨ (mantenido: selector de Android) o entrar en una contraseña. Al cambiar de teclado mientras graba, el audio queda para reintentar; al salir de la app, se transcribe y se copia.

**Costo:** ponerla lleva dos pasos. En Gboard, si no muestra 🌐, se mantiene la barra espaciadora y se elige de la lista. Tras configurarla no era evidente que faltaba eso.

**Verificado** en emuladores Android 12 y 15 con Groq simulado: dictar, borrar, deshacer, error y reintento, cancelar, cambiar de teclado, salir, contraseña y matar el proceso (la barra vuelve; se pierde lo que se estaba grabando). En un Xiaomi con Android 12, cambiar entre Gboard y la barra; su dueño confirmó que le funciona.

**Falta:** la instalación desde el navegador y mirar el portapapeles al salir grabando. No está en el repositorio F-Droid: no avisa de versiones nuevas.
