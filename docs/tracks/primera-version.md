---
title: Estado y decisiones
status: active
next: "Usarla y anotar casos reales; no agregar funciones por adelantado."
---

# Estado · 0.5.0

**Cómo funciona:** un toque graba, otro transcribe con Groq `whisper-large-v3-turbo`, español fijo y sin prompt (un prompt puede hacer aparecer texto no dictado). ✕ cancela o descarta. Si no hay campo activo o no se pudo comprobar que el texto entró, queda en el portapapeles y avisa.

**Android 13+:** escribe por la entrada directa de accesibilidad (`InputMethod`), sin leer la pantalla.

**Android 12:** esa entrada no existe. Toma el campo activo y pega con el portapapeles. Chrome informa como foco su contenedor, por eso se recuerda el último campo que avisó. Chrome 91 acepta pegar y no pega nada: con el campo vacío se pone el texto; con texto previo queda copiado y avisa.

**Iconito:** tamaño y transparencia en reposo configurables. Grabando o con error se ve siempre opaco.

**Barra (desde la 0.5.0):** mantener apretado el micrófono cambia el teclado por `Barra`, un teclado propio de una fila: volver, deshacer dictado, micrófono, borrar, Enter. Opcional; se activa una vez en los ajustes de Android.
- Vale para ese campo: al salir, en una contraseña o si Android reinicia la app, vuelve el teclado de siempre.
- Escribe directo en el campo, sin portapapeles, también en Android 12.
- Deshacer sólo borra si el dictado sigue justo antes del cursor.
- Descartado: un segundo botón ⌨ junto al micrófono, por invasivo, y con él la opción de sólo ocultar el teclado. Funcionaba; está en el commit 91fac61.
- Verificada en emuladores Android 12 y 15 con Groq simulado, también grabando, en contraseñas y al matar el proceso con la barra puesta; Chrome, sólo en Android 12. Aprobada por su dueño tras usarla en un teléfono con Android 12.
- Ya pasaba antes: en Chrome 91, dictar en un editor rico vacío deja el cursor al principio. Con la barra no.

**Verificado:** en emuladores Android 12 y 15, con Groq simulado, error y reintento, cancelar grabando y transcribiendo, salir de la app, pantalla apagada y contraseña; sólo en Android 15, sin conexión, silencio, reinicio con audio pendiente, girar y Groq real. En un teléfono con Android 12, uso real confirmado por su dueño.

**Servicio detenido (desde la 0.4.0):** en un Xiaomi con Android 12, limpiar las apps recientes mató el proceso (`SwipeUpClean`) y, con el inicio automático denegado, Android dejó el servicio habilitado pero caído. En ese teléfono abrir la app no lo revivió: hay que apagarlo y prenderlo en Accesibilidad. La app no puede hacerlo sola sin un permiso que se da por ADB; no se pide.
- La pantalla muestra arriba el estado real (`Dictado.conectado`, no la lista de Android): listo, con un campo para probar, o detenido, con los pasos.
- Ya configurada, no queda en recientes. Límite: si se abren recientes desde la propia Fixvox, Android la muestra igual.
- Si Groq rechazó la clave, al comprobarla o al dictar, no dice «listo» hasta guardar otra; sin conexión no se da por rechazada.
- Los ajustes de Android se abren en su propia tarea: antes, al salir desde ahí, el ícono de Fixvox los volvía a abrir.
- En Xiaomi avisa del inicio automático.
- Verificado en emuladores Android 12 y 15: sin configurar, listo, caído, vuelta al reactivar, recientes y dictado con Groq simulado. El aviso de marca, sólo forzándolo. En el Xiaomi real, con inicio automático, deslizar su tarjeta mató el proceso (`SwipeUpClean`) y el servicio volvió solo en unos 2 segundos. Su dueño confirmó que esta versión le funciona. La limpieza general (✕) no se probó por separado.
- Para probar: `uiautomator` suspende los servicios de accesibilidad y falsea el estado; usar capturas. El estado caído se logra matando el proceso varias veces seguidas.

**Fixvox Barra:** app aparte, publicada como `barra-v0.6.0`, sin iconito ni accesibilidad. Su estado está en la rama `barra`. Su dueño usa ésa en su teléfono.

**Distribución:** se recomienda el repositorio F-Droid propio, https://jpsala.github.io/fixvox-android/. Play Protect bloqueó el APK bajado con Chrome en un Android 12, por origen más accesibilidad; en ese mismo teléfono la instalación desde F-Droid funcionó, según su dueño. Falta comprobar una actualización por F-Droid y otros teléfonos.

**Catálogos (revisados el 29/12/2026), sin solicitud enviada:**
- [F-Droid oficial](https://f-droid.org/docs/Inclusion_Policy/) exige seis meses activos en público o usuarios comprobados; la regla es de diciembre de 2026. Por tiempo, desde el 29/06/2027. [Receta y solicitud listas](../../fdroid/oficial/solicitud.md): la receta pasa `fdroid lint` y el escáner no halló problemas. La compilación en Linux dio un APK idéntico al de Windows, con Java 17 y 21, en el código posterior a la 0.3.0.
- [IzzyOnDroid](https://izzyondroid.org/docs/general/AppInclusionPolicy/) no acepta código generado con IA ni apps que dependan de esos servicios. No enviar ni ocultarlo.

**Verificación de desarrolladores de Android (revisado el 30/12/2026):** Google [la extiende al mundo desde enero de 2027](https://developer.android.com/blog/posts/android-developer-verification-2027), primero en algunas tiendas. Sin registrarse, instalar fuera de Google Play se va a complicar para las dos apps. Pendiente de decidir: cuenta completa (US$25 e identidad) o limitada (gratis, hasta 50 dispositivos).

**Sin explicar:** un primer pedido a Groq falló una vez y anduvo al reintentar. El motivo y la demora quedan en `adb logcat -s Fixvox`, sin texto ni clave.
