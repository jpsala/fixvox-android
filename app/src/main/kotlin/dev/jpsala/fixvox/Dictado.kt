package dev.jpsala.fixvox

import android.Manifest
import android.annotation.TargetApi
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

/** Tocar, hablar, tocar: el texto va al campo activo. Todo el estado vive acá, en el hilo principal. */
class Dictado : AccessibilityService() {
    private val hilo = Handler(Looper.getMainLooper())
    private var burbuja: Burbuja? = null
    var estado = Estado.LISTO
        private set
    val enCurso get() = estado != Estado.LISTO
    /** Lo último que se escribió, tal cual entró. */
    @Volatile var ultimo: String? = null
    private var oculto = false
    private var grabador: MediaRecorder? = null
    private var pedido: Groq? = null
    private var inicio = 0L
    private var pico = 0
    private var tocado: AccessibilityNodeInfo? = null

    /** Se graba en uno y se pasa al otro al terminar: el pendiente siempre es un audio completo. */
    private val grabando by lazy { File(filesDir, "grabando.m4a") }
    private val pendiente by lazy { File(filesDir, "pendiente.m4a") }

    @TargetApi(33)
    override fun onCreateInputMethod() = object : InputMethod(this) {
        override fun onStartInput(attribute: EditorInfo, restarting: Boolean) = revisarCampo()
        override fun onFinishInput() = revisarCampo()
    }

    private val alApagar = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (estado == Estado.GRABANDO) terminar() }
    }

    override fun onServiceConnected() {
        burbuja = Burbuja(this, ::tocar, ::cerrar, ::ponerTeclado)
        registerReceiver(alApagar, IntentFilter(Intent.ACTION_SCREEN_OFF))
        cambiar(if (pendiente.exists()) Estado.FALLO else Estado.LISTO)
        softKeyboardController.showMode = SHOW_MODE_AUTO // Por si quedó oculto de antes.
        actual = this
        conectado = true
        hilo.postDelayed(::soltarBarra, 1_500)
    }

    override fun onUnbind(intent: Intent): Boolean { actual = null; conectado = false; return super.onUnbind(intent) }

    override fun onDestroy() {
        actual = null
        conectado = false
        hilo.removeCallbacksAndMessages(null)
        if (burbuja != null) unregisterReceiver(alApagar)
        soltarGrabador()
        pedido?.cancelar()
        burbuja?.visible(false)
        burbuja = null
        super.onDestroy()
    }

    /** Sólo llegan en Android 12. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        event.source?.takeIf { it.isEditable }?.let { tocado = it }
        revisarCampo()
    }
    override fun onInterrupt() = Unit
    override fun onConfigurationChanged(nueva: Configuration) { burbuja?.reubicar() }

    private fun ponerTeclado(cual: Teclado) {
        when (cual) {
            Teclado.NORMAL -> {
                ocultar(false)
                // Android deja de esconderlo, pero no siempre lo vuelve a mostrar.
                if (DIRECTO) avisar("Tocá el campo para ver el teclado") else campoActivo()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            Teclado.OCULTO -> ocultar(true)
            Teclado.BARRA -> {
                val barra = ComponentName(this, Barra::class.java)
                val id = getSystemService(InputMethodManager::class.java).enabledInputMethodList.firstOrNull { it.component == barra }?.id
                if (id == null) {
                    avisar("Primero activá «Fixvox · barra» en la lista")
                    startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                }
                Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.takeIf { it != id }?.let { Barra.recordar(this, it) }
                if (!softKeyboardController.switchToInputMethod(id)) avisar("No se pudo poner la barra")
            }
        }
    }

    /** Si Android cerró la app con la barra puesta, quedaría como el teclado de siempre. */
    private fun soltarBarra() {
        val puesto = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.let(ComponentName::unflattenFromString)
        if (puesto == ComponentName(this, Barra::class.java) && Barra.actual?.aLaVista != true) {
            Barra.previo(this)?.let { softKeyboardController.switchToInputMethod(it) }
        }
    }

    private fun ocultar(si: Boolean) {
        hilo.removeCallbacks(devolver)
        if (!softKeyboardController.setShowMode(if (si) SHOW_MODE_HIDDEN else SHOW_MODE_AUTO) && si) return avisar("No se pudo ocultar el teclado")
        oculto = si
        burbuja?.tecladoOculto(si)
    }

    /** Fuera del campo, o en una contraseña, el teclado tiene que estar. */
    private val devolver = Runnable { if (oculto && !enCampo()) ocultar(false) }

    fun tocar() {
        when (estado) {
            Estado.LISTO -> grabar()
            Estado.GRABANDO -> terminar()
            Estado.FALLO -> transcribir()
            Estado.TRANSCRIBIENDO -> Unit
        }
    }

    fun cerrar() {
        pedido?.cancelar()
        pedido = null
        soltarGrabador()
        grabando.delete()
        pendiente.delete()
        cambiar(Estado.LISTO)
    }

    private fun grabar() {
        if (Clave.leer(this) == null || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, Ajustes::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val g = MediaRecorder(this)
        grabador = g
        try {
            g.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            g.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            g.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            g.setAudioChannels(1)
            g.setAudioSamplingRate(16_000)
            g.setAudioEncodingBitRate(48_000)
            g.setMaxFileSize(24_000_000) // Groq acepta hasta 25 MB: más de una hora.
            g.setOutputFile(grabando)
            g.setOnInfoListener { _, que, _ ->
                if (que == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED && estado == Estado.GRABANDO) terminar()
            }
            g.prepare()
            g.start()
        } catch (_: Exception) {
            soltarGrabador()
            avisar("No se pudo usar el micrófono")
            return
        }
        inicio = SystemClock.elapsedRealtime()
        pico = 0
        cambiar(Estado.GRABANDO)
        hilo.post(reloj)
    }

    private val reloj = object : Runnable {
        override fun run() {
            pico = maxOf(pico, grabador?.maxAmplitude ?: return)
            val s = ((SystemClock.elapsedRealtime() - inicio) / 1000).toInt()
            burbuja?.segundos(s)
            Barra.actual?.segundos(s)
            hilo.postDelayed(this, 250)
        }
    }

    private fun terminar() {
        pico = maxOf(pico, grabador?.maxAmplitude ?: 0)
        val completo = runCatching { grabador?.stop() }.isSuccess // Falla si se tocó dos veces enseguida.
        soltarGrabador()
        if (!completo || !grabando.renameTo(pendiente)) {
            grabando.delete()
            cambiar(Estado.LISTO)
            avisar("Fue muy corto")
        } else if (pico < SILENCIO) {
            // Whisper inventa frases con el silencio. Queda guardado por si igual se quiere probar.
            fallar("No se escuchó nada")
        } else {
            transcribir()
        }
    }

    private fun transcribir() {
        val clave = Clave.leer(this) ?: return fallar("Falta la clave de Groq")
        val este = Groq(clave)
        pedido = este
        cambiar(Estado.TRANSCRIBIENDO)
        val desde = SystemClock.elapsedRealtime()
        thread {
            val resultado = runCatching { este.transcribir(pendiente) }
            hilo.post {
                if (pedido !== este) return@post // Cancelado.
                pedido = null
                if (resultado.isSuccess) Clave.anotar(this, false) else if (resultado.exceptionOrNull() is Groq.Rechazo) Clave.anotar(this, true)
                Log.i("Fixvox", "Groq: ${SystemClock.elapsedRealtime() - desde} ms, pico $pico")
                resultado.fold(::entregar) { fallar(if (it is Groq.Falla) it.message!! else "No se pudo transcribir") }
            }
        }
    }

    private fun entregar(texto: String) {
        if (texto.isEmpty()) return fallar("No se entendió nada")
        ultimo = null
        val barra = porBarra(texto)
        val escribir = if (barra != null) barra else if (!enCampo()) null else if (DIRECTO) porConexion(texto) else porPegado(texto)
        thread {
            val entro = escribir != null && runCatching(escribir).getOrDefault(false)
            hilo.post {
                if (entro) {
                    ultimo = ultimo ?: texto
                } else {
                    copiar(texto)
                    avisar(if (escribir == null) "Texto copiado: pegalo donde quieras" else "Si no apareció, pegalo: está copiado")
                }
                pendiente.delete()
                cambiar(Estado.LISTO)
            }
        }
    }

    /** Con la barra puesta se escribe como cualquier teclado, también en Android 12. */
    private fun porBarra(texto: String): (() -> Boolean)? {
        val conexion = Barra.actual?.conexion ?: return null
        return {
            val todo = separar(conexion.getTextBeforeCursor(1, 0), texto)
            conexion.commitText(todo, 1)
            quedo(texto) { conexion.getTextBeforeCursor(COLA + 10, 0) }.also { if (it) ultimo = todo }
        }
    }

    private fun copiar(texto: String) =
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Dictado", texto))

    /** Android 13+: escribe como un teclado. No hay respuesta de si la app lo aceptó: se mira si quedó antes del cursor. */
    @TargetApi(33)
    private fun porConexion(texto: String): (() -> Boolean)? {
        val conexion = inputMethod?.currentInputConnection ?: return null
        return {
            conexion.commitText(separar(conexion.getSurroundingText(1, 0, 0)?.text, texto), 1, null)
            quedo(texto) { conexion.getSurroundingText(COLA + 10, 0, 0)?.text }
        }
    }

    /** Android 12: pega en el cursor. Reemplazar todo el texto del campo evitaría el portapapeles, pero rompe editores ricos. */
    private fun porPegado(texto: String): (() -> Boolean)? {
        val campo = campoActivo() ?: return null
        val antes = if (campo.isShowingHintText) null else campo.text?.take(maxOf(campo.textSelectionStart, 0))
        copiar(separar(antes, texto))
        val previo = campo.text?.toString().orEmpty()
        fun entro() = quedo(texto) { campo.refresh(); campo.text?.takeIf { it.toString() != previo } }
        return {
            // Hay versiones de Chrome que aceptan pegar y no pegan nada. Con el campo vacío se puede poner el texto sin pisar nada.
            campo.performAction(AccessibilityNodeInfo.ACTION_PASTE) && entro() ||
                antes.isNullOrBlank() && (previo.isBlank() || campo.isShowingHintText) && ponerTodo(campo, texto) && entro()
        }
    }

    private fun ponerTodo(campo: AccessibilityNodeInfo, texto: String): Boolean {
        val dato = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto) }
        if (!campo.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, dato)) return false
        campo.performAction(
            AccessibilityNodeInfo.ACTION_SET_SELECTION,
            Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, texto.length)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, texto.length)
            },
        )
        return true
    }

    private fun separar(antes: CharSequence?, texto: String) =
        if (antes.isNullOrEmpty() || antes.last().isWhitespace()) texto else " $texto"

    private fun quedo(texto: String, leer: () -> CharSequence?): Boolean = (1..5).any {
        Thread.sleep(150)
        leer()?.contains(texto.takeLast(COLA)) == true
    }

    private fun fallar(motivo: String) {
        Log.w("Fixvox", "$motivo (pico $pico)") // Nunca el texto ni la clave.
        cambiar(Estado.FALLO)
        avisar("$motivo. El audio está guardado")
    }

    private fun cambiar(nuevo: Estado) {
        estado = nuevo
        burbuja?.mostrar(nuevo)
        Barra.actual?.mostrar(nuevo)
        revisarCampo()
    }

    /** Se ve en un campo de texto, o en cualquier lado mientras haya algo en curso. */
    fun revisarCampo() {
        hilo.removeCallbacks(ajustarVista)
        hilo.postDelayed(ajustarVista, 200) // Al pasar de un campo a otro se cierra y se abre: no parpadear.
    }

    private val ajustarVista = Runnable {
        val campo = enCampo()
        burbuja?.visible(Barra.actual?.aLaVista != true && (estado == Estado.GRABANDO || estado == Estado.TRANSCRIBIENDO || campo))
        hilo.removeCallbacks(devolver)
        if (oculto && !campo) hilo.postDelayed(devolver, 700)
    }

    /** En Chrome el foco que informa Android es su contenedor: ahí vale el último campo que avisó, si sigue activo. */
    private fun campoActivo(): AccessibilityNodeInfo? {
        val foco = findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        val campo = if (foco.isEditable) foco else tocado?.takeIf { it.refresh() && it.isFocused && it.isEditable && it.windowId == foco.windowId }
        return campo?.takeIf { !it.isPassword }
    }

    private fun enCampo() = if (DIRECTO) hayEntrada() else campoActivo() != null

    @TargetApi(33)
    private fun hayEntrada(): Boolean {
        val entrada = inputMethod?.takeIf { it.currentInputStarted } ?: return false
        val tipo = entrada.currentInputEditorInfo?.inputType ?: return false
        if (tipo == InputType.TYPE_NULL) return false
        return !Barra.esClave(tipo)
    }

    private fun soltarGrabador() {
        hilo.removeCallbacks(reloj)
        grabador?.release()
        grabador = null
    }

    private fun avisar(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()

    companion object {
        var actual: Dictado? = null
            private set

        /** Android puede tener el servicio habilitado y caído: sólo esto dice si anda. Ajustes corre en el mismo proceso. */
        var conectado = false
            private set(si) { field = si; alConectar?.invoke() }
        var alConectar: (() -> Unit)? = null

        private const val SILENCIO = 300 // De 32767.
        private const val COLA = 20
        private val DIRECTO = Build.VERSION.SDK_INT >= 33
    }
}
