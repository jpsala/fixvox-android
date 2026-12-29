---
title: Estado y decisiones
status: active
next: "Probar en un teléfono la instalación desde el repositorio F-Droid; si pasa, recomendarla en el README."
---

# Estado · 0.3.0

**Cómo funciona:** un toque graba, otro transcribe con Groq `whisper-large-v3-turbo`, español fijo y sin prompt (un prompt puede hacer aparecer texto no dictado). ✕ cancela o descarta. Si no hay campo activo o no se pudo comprobar que el texto entró, queda en el portapapeles y avisa.

**Android 13+:** escribe por la entrada directa de accesibilidad (`InputMethod`), sin leer la pantalla.

**Android 12:** esa entrada no existe. Toma el campo activo y pega con el portapapeles. Chrome informa como foco su contenedor, por eso se recuerda el último campo que avisó. Chrome 91 acepta pegar y no pega nada: con el campo vacío se pone el texto; con texto previo queda copiado y avisa.

**Iconito:** tamaño y transparencia en reposo configurables. Grabando o con error se ve siempre opaco.

**Verificado:** en emuladores Android 12 y 15, con Groq simulado, error y reintento, cancelar grabando y transcribiendo, salir de la app, pantalla apagada y contraseña; sólo en Android 15, sin conexión, silencio, reinicio con audio pendiente, girar y Groq real. En un teléfono con Android 12, uso real confirmado por su dueño.

**Distribución, abierto:** Play Protect bloqueó la 0.3.0 bajada de GitHub con Chrome en un Android 12, por origen más accesibilidad. Por USB la 0.2.0 había entrado. Repositorio F-Droid propio publicado en https://jpsala.github.io/fixvox-android/; **falta comprobar en un teléfono si Play Protect lo deja pasar**. Si no: apelar ante Google (gratis, sin garantía) o prueba interna de Google Play.

**Sin explicar:** un primer pedido a Groq falló una vez y anduvo al reintentar. El motivo y la demora quedan en `adb logcat -s Fixvox`, sin texto ni clave.
