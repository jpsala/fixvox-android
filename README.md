# Fixvox para Android

Dictar en cualquier app: tocás, hablás, tocás de nuevo, y el texto aparece donde estabas escribiendo. Hay **dos aplicaciones**, según cómo prefieras tener el micrófono.

| | **Fixvox** | **Fixvox Barra** |
|---|---|---|
| Qué es | Un micrófono flotante sobre tu teclado de siempre | Un teclado de una sola fila, con el micrófono en el medio |
| Conviene si | Dictás y escribís a la par | Sobre todo dictás, y querés más pantalla libre |
| Cómo aparece | Solo, al tocar un campo de texto | La elegís como teclado y queda puesta hasta que volvés al tuyo |
| Permisos | Micrófono y **accesibilidad** | Micrófono. **Sin accesibilidad** |
| Actualizaciones | Avisa F-Droid | A mano, desde esta página |
| Descarga | **[⬇ Instalar con F-Droid](#instalar)** · [APK 0.5.0](https://github.com/jpsala/fixvox-android/releases/latest/download/Fixvox.apk) | **[⬇ APK 0.6.0](https://github.com/jpsala/fixvox-android/releases/download/barra-v0.6.0/Fixvox-Barra.apk)** · [cómo ponerla](#fixvox-barra) |

Las dos necesitan Android 12 o más nuevo y una [clave de Groq](https://console.groq.com/keys) propia, que es gratuita. Son independientes: podés instalar una o las dos, y cada una guarda su clave. [Todas las versiones](https://github.com/jpsala/fixvox-android/releases).

## Fixvox

![En reposo, grabando y con el texto ya escrito](docs/img/dictado.png)

- Aparece sólo cuando estás en un campo de texto, y se oculta en las contraseñas.
- Mientras graba muestra el tiempo y una ✕ para cancelar.
- Si falla la conexión, guarda el audio y te deja reintentar.
- Si una app no acepta el texto, te lo deja copiado para pegarlo.
- Se arrastra a cualquier altura de los dos bordes. Podés elegir su tamaño y su transparencia.
- Si el teclado te quita lugar, **mantené apretado el micrófono** y lo cambia por una barra de una sola fila.

Es simple a propósito: transcribe en español y no corrige ni reescribe lo que decís.

### La barra dentro de Fixvox

![Con el teclado, con la barra y grabando desde la barra](docs/img/barra.png)

Mantené apretado el micrófono para ponerla y de nuevo para volver a tu teclado. De izquierda a derecha:

- **Teclado:** vuelve al de siempre.
- **Deshacer:** borra de una vez lo último que dictaste. Mientras graba, es la ✕ para cancelar.
- **Micrófono:** un toque graba, otro transcribe.
- **Borrar:** un toque borra una letra; mantenido, palabras enteras.
- **Enter:** salto de línea, o la acción de la app, como buscar o enviar.

Vale para el campo donde estás: al salir, o en una contraseña, vuelve tu teclado solo.

## Instalar

Estos pasos son para **Fixvox**. Para la otra, ver [Fixvox Barra](#fixvox-barra).

### 1. Agregar el repositorio en F-Droid

[F-Droid](https://f-droid.org) es una tienda de apps libres. Fixvox no está en su catálogo general: se agrega este repositorio una sola vez.

1. Instalá [F-Droid](https://f-droid.org), si no lo tenés.
2. En el teléfono, abrí **[esta página](https://jpsala.github.io/fixvox-android/)**, tocá **Agregar el repositorio** y confirmá en F-Droid con **Add repository**.
3. Buscá **Fixvox** en F-Droid y tocá **Instalar**. La primera vez, Android pide autorizar a F-Droid a instalar apps.

<details>
<summary>Agregarlo a mano o con un QR</summary>

En F-Droid, entrá a los repositorios desde los ajustes, tocá **+** y escaneá este código o pegá la dirección:

![Código QR del repositorio](docs/img/fdroid-qr.png)

```
https://jpsala.github.io/fixvox-android/fdroid/repo?fingerprint=12D9E5A24C7FF9BD98F763816E80A00031D39FF0F1F0AA88624DC29960EEB247
```

</details>

### 2. Configurar Fixvox

Abrí la app y seguí los tres pasos:

- **Clave de Groq.** Creá una gratis en [console.groq.com/keys](https://console.groq.com/keys), pegala y tocá **Guardar y comprobar**. La transcripción usa tu cuenta: Groq tiene un nivel gratuito con [límites](https://console.groq.com/docs/rate-limits).
- **Micrófono.** Tocá **Permitir**.
- **Accesibilidad.** Tocá **Activar** y elegí **Fixvox · dictado**.

Después tocá cualquier campo de texto, tocá el micrófono azul, hablá y volvé a tocarlo.

**La barra es opcional.** La primera vez que mantengas apretado el micrófono se abre la lista de teclados de Android: activá **Fixvox · barra** y volvé a intentarlo. Android advierte que un teclado puede registrar lo que escribís; lo hace con todos los que se instalan.

### Actualizar

Las versiones nuevas aparecen en F-Droid. Al actualizar se conservan la clave y los ajustes.

### Si algo no anda

- **F-Droid no encuentra Fixvox:** falta agregar el repositorio o todavía se está actualizando. Deslizá hacia abajo en F-Droid y buscá de nuevo.
- **«App blocked to protect your device» (Play Protect):** en algunos teléfonos Google bloquea toda app que pida accesibilidad si se instala desde el navegador, un mensaje o el administrador de archivos. [Es una regla por origen y permiso](https://developers.google.com/android/play-protect/warning-dev-guidance), no un virus detectado. Instalala con F-Droid o desde una computadora, con la depuración USB activada: `adb install -r Fixvox.apk`.
- **Android no deja activar la accesibilidad («ajuste restringido»):** en Android 13 o más nuevo, abrí la información de la app, tocá ⋮ y **Permitir ajustes restringidos**.
- **El micrófono deja de aparecer:** algunos teléfonos, como los Xiaomi, cierran apps para ahorrar batería. Activá **Inicio automático** (Ajustes → Aplicaciones → Administrar aplicaciones → Inicio automático en segundo plano) y elegí batería **Sin restricciones** en la información de la app. Después, en Accesibilidad, apagá **Fixvox · dictado** y volvé a prenderlo: aunque figure activado, puede estar detenido.
- **Una app de banco se queja:** algunas no aceptan ningún servicio de accesibilidad activo. Desactivalo mientras la usás.

## Fixvox Barra

Es la misma barra, pero como aplicación aparte: no tiene iconito flotante ni pide accesibilidad.

1. Descargá [Fixvox-Barra.apk](https://github.com/jpsala/fixvox-android/releases/download/barra-v0.6.0/Fixvox-Barra.apk) en el teléfono y abrilo. Android pide autorizar al navegador a instalar apps.
2. Abrí **Fixvox Barra** y seguí los tres pasos: clave de Groq, micrófono y activar el teclado. Android advierte que un teclado puede registrar lo que escribís; lo hace con todos los que se instalan.
3. Para ponerla, tocá un campo de texto. En Gboard, **mantené apretada la barra espaciadora** y elegí **Fixvox Barra**; en otros teclados, usá la tecla 🌐.
4. Para volver a tu teclado, tocá **⌨**. En las contraseñas vuelve solo.

Las teclas son [las mismas](#la-barra-dentro-de-fixvox). Si tocás ⌨ mientras graba, el audio queda guardado para reintentar. Su código está en la rama [`barra`](https://github.com/jpsala/fixvox-android/tree/barra).

## Privacidad

Vale para las dos, salvo accesibilidad, que sólo la usa Fixvox.

- **El audio va del teléfono a Groq** para transcribirlo, con tu clave. No pasa por ningún otro servidor, y no hay estadísticas ni anuncios.
- **El audio se borra del teléfono** cuando el texto se entrega o cuando lo descartás.
- **La clave se guarda cifrada** en el teléfono y no entra en las copias de seguridad.
- **Accesibilidad** es la única forma que da Android de escribir en otra app. En Android 13 o más nuevo, Fixvox **no puede leer la pantalla**. En Android 12 ese permiso incluye leerla: se usa sólo para encontrar el campo activo, pegar ahí y comprobar que el texto entró. En esa versión, el texto dictado queda también en el portapapeles, salvo que uses la barra.
- **La barra** mira sólo el texto junto al cursor, para separar palabras, borrar y deshacer. No guarda ni envía lo que escribís.

## Compilar

Necesitás JDK 21 y el SDK de Android 36, con `JAVA_HOME` y `ANDROID_HOME` configurados.

```bash
./construir.sh
```

Sin la firma oficial, el APK se firma con tu clave de desarrollo. Para probar sin gastar en Groq, `prueba/servidor.py` simula sus respuestas y sus errores.

Las versiones publicadas llevan esta huella SHA-256 en el certificado:

```
9584856daffebbd8ecbe9bcb1b12b4e19efb23d1f9954e3babb17d6f91d4a4c7
```

## Licencia

[MIT](LICENSE). Los íconos son de [Material Icons](https://github.com/google/material-design-icons), de Google, con licencia Apache 2.0.
