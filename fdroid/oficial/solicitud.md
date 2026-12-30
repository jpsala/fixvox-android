# Solicitud para el catálogo oficial de F-Droid

**Sin enviar.** La envía el dueño del repo, o alguien con su OK expreso, cuando se cumpla la política.

## Antes de enviar

1. Releer la [política](https://f-droid.org/docs/Inclusion_Policy/) y el [formulario](https://gitlab.com/fdroid/fdroiddata/-/blob/master/.gitlab/merge_request_templates/Default.md): cambiaron en diciembre de 2026. Piden seis meses de mantenimiento activo en público (desde el 29/06/2027) o usuarios comprobados.
2. Publicar una versión posterior a la 0.3.0, que todavía no es reproducible, y confirmar que pasó «Comparar con el publicado» en GitHub Actions.
3. Completar en la [receta](dev.jpsala.fixvox.android.yml) versión, código y commit completo de esa etiqueta. Validarla con `fdroid lint`.
4. Volver a comparar con las apps parecidas del catálogo y corregir el texto si cambió algo.
5. En un fork público de `fdroiddata`: agregar sólo `metadata/dev.jpsala.fixvox.android.yml`, esperar los controles y abrir el pedido con el formulario vigente.

## Texto

**New app: Fixvox**

> Fixvox is a floating microphone for dictating into any app without switching keyboards. Tap, speak, tap again, and the text is written into the active field. I am the author.
>
> **How it differs.** Ramblr is the closest app in the catalogue: it also uses a floating button and offers much more, including offline transcription and text cleanup. Fixvox deliberately does one thing: raw Spanish transcription, in about 740 lines of Kotlin with no runtime libraries beyond the Kotlin standard library, and a 2 MB APK. On Android 13+ its accessibility service declares that it cannot read the screen (`canRetrieveWindowContent="false"`) and writes through the accessibility input method API. The interface is in Spanish.
>
> **Anti-feature.** NonFreeNet: transcription requires Groq, with a key supplied by the user. There is no offline mode.
>
> **Accessibility.** On Android 12 the input method API does not exist, so there the service can read window content. It is used only to find the active field, paste the text and check that it arrived.
>
> **AI disclosure.** The code was written by an AI agent under my direction. I use the app on my own phone.
>
> **Reproducible builds.** Enabled, with upstream signature. CI rebuilds each release on Linux and compares it with the published APK.
>
> **Six months in public.** _Completar con hechos: fecha de publicación, versiones y usuarios que se puedan mostrar._
