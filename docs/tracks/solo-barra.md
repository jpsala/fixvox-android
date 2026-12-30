---
title: Prueba sin iconito ni accesibilidad
status: active
next: "Que su dueño la compare unos días con la 0.5.0 y decida si reemplaza al iconito."
---

# Prueba: sólo la barra

Rama local `solo-barra`, sin publicar. App aparte («Fixvox Barra», `dev.jpsala.fixvox.barra`) para convivir con la publicada; la clave se carga de nuevo.

**Por qué:** con la barra, el iconito puede sobrar, y sin él no hace falta accesibilidad. Accesibilidad es la causa del bloqueo de Play Protect y del servicio que MIUI dejó detenido. El código baja de 1047 a 569 líneas.

**Qué cambia:** `Barra` graba y transcribe. Queda puesta hasta tocar ⌨ (mantenido: selector de Android) o entrar en una contraseña. Al cambiar de teclado mientras graba, el audio queda para reintentar; al salir de la app, se transcribe y se copia.

**Lo que decide:** si poner la barra con 🌐 o el selector de Android es cómodo; ya no hay acceso de un toque. En el Xiaomi de su dueño Gboard no muestra 🌐: se llega manteniendo la barra espaciadora y eligiendo de la lista. Tras configurarla, no era evidente que faltaba ese paso.

**Verificado** en emuladores Android 12 y 15 con Groq simulado: dictar, borrar, deshacer, error y reintento, cancelar, cambiar de teclado, salir, contraseña y matar el proceso (la barra vuelve; se pierde lo que se estaba grabando).
**Falta:** grabar en un teléfono real, comprobar que Play Protect no la bloquee bajada del navegador y mirar el portapapeles al salir grabando.

**Si se adopta:** decidir si conserva el `applicationId` publicado, para que se actualice, y rehacer README, descripciones y capturas.
