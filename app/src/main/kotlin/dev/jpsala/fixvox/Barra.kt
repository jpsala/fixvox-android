package dev.jpsala.fixvox

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

enum class Estado { LISTO, GRABANDO, TRANSCRIBIENDO, FALLO }

/** Un teclado de una sola fila: tocar, hablar, tocar, y el texto va al campo. Todo el estado vive acá, en el hilo principal. */
class Barra : InputMethodService() {
    private val hilo = Handler(Looper.getMainLooper())
    private var estado = Estado.LISTO
    private var grabador: MediaRecorder? = null
    private var pedido: Groq? = null
    private var inicio = 0L
    private var pico = 0
    /** Lo último que se escribió, tal cual entró. */
    private var ultimo: String? = null
    private var aLaVista = false

    private var izquierda: ImageView? = null
    private var microfono: ImageView? = null
    private var tiempo: TextView? = null

    /** Se graba en uno y se pasa al otro al terminar: el pendiente siempre es un audio completo. */
    private val grabando by lazy { File(filesDir, "grabando.m4a") }
    private val pendiente by lazy { File(filesDir, "pendiente.m4a") }

    private val alApagar = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (estado == Estado.GRABANDO) terminar() }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(alApagar, IntentFilter(Intent.ACTION_SCREEN_OFF))
        if (pendiente.exists()) estado = Estado.FALLO
    }

    /** También al cambiar de teclado: lo que se estaba grabando o transcribiendo queda para reintentar. */
    override fun onDestroy() {
        unregisterReceiver(alApagar)
        hilo.removeCallbacksAndMessages(null)
        if (estado == Estado.GRABANDO) guardar()
        pedido?.cancelar()
        pedido = null
        super.onDestroy()
    }

    // --- Dictado ---

    private fun tocar() {
        when (estado) {
            Estado.LISTO -> grabar()
            Estado.GRABANDO -> terminar()
            Estado.FALLO -> transcribir()
            Estado.TRANSCRIBIENDO -> Unit
        }
    }

    private fun cancelar() {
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
            tiempo?.text = "%d:%02d".format(s / 60, s % 60)
            hilo.postDelayed(this, 250)
        }
    }

    /** Cierra la grabación y la deja pendiente. False si no llegó a haber audio. */
    private fun guardar(): Boolean {
        pico = maxOf(pico, runCatching { grabador?.maxAmplitude }.getOrNull() ?: 0)
        val completo = runCatching { grabador?.stop() }.isSuccess // Falla si se tocó dos veces enseguida.
        soltarGrabador()
        return (completo && grabando.renameTo(pendiente)).also { if (!it) grabando.delete() }
    }

    private fun terminar() {
        if (!guardar()) {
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
        val tipo = currentInputEditorInfo?.inputType ?: InputType.TYPE_NULL
        val conexion = currentInputConnection?.takeIf { aLaVista && !esClave(tipo) }
        ultimo = null
        thread {
            val entro = conexion?.let { c -> runCatching { escribir(c, texto) }.getOrNull() }
            hilo.post {
                ultimo = entro
                if (entro == null) {
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Dictado", texto))
                    avisar(if (conexion == null) "Texto copiado: pegalo donde quieras" else "Si no apareció, pegalo: está copiado")
                }
                pendiente.delete()
                cambiar(Estado.LISTO)
            }
        }
    }

    /** No hay respuesta de si la app lo aceptó: se mira si quedó antes del cursor. */
    private fun escribir(c: InputConnection, texto: String): String? {
        val antes = c.getTextBeforeCursor(1, 0)
        val todo = if (antes.isNullOrEmpty() || antes.last().isWhitespace()) texto else " $texto"
        c.commitText(todo, 1)
        val quedo = (1..5).any { Thread.sleep(150); c.getTextBeforeCursor(COLA + 10, 0)?.contains(texto.takeLast(COLA)) == true }
        return todo.takeIf { quedo }
    }

    private fun fallar(motivo: String) {
        Log.w("Fixvox", "$motivo (pico $pico)") // Nunca el texto ni la clave.
        cambiar(Estado.FALLO)
        avisar("$motivo. El audio está guardado")
    }

    private fun soltarGrabador() {
        hilo.removeCallbacks(reloj)
        grabador?.release()
        grabador = null
    }

    // --- Teclado ---

    override fun onEvaluateFullscreenMode() = false
    override fun onEvaluateInputViewShown(): Boolean { super.onEvaluateInputViewShown(); return true }

    override fun onCreateInputView(): View {
        val fila = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(0xFF202124.toInt()) }
        fun tecla(imagen: Int, nombre: String, hacer: () -> Unit) = ImageView(this).apply {
            setImageResource(imagen)
            contentDescription = nombre
            setPadding(px(12), px(12), px(12), px(12))
            setOnClickListener { hacer() }
            fila.addView(this, LinearLayout.LayoutParams(0, px(48), 1f))
        }
        tecla(R.drawable.teclado, "Volver al teclado", ::volver)
            .setOnLongClickListener { getSystemService(InputMethodManager::class.java).showInputMethodPicker(); true }
        izquierda = tecla(R.drawable.deshacer, "Deshacer el dictado") { if (estado == Estado.LISTO) deshacer() else cancelar() }
        microfono = tecla(R.drawable.microfono, "Dictar", ::tocar)
        tiempo = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt()); textSize = 14f; gravity = Gravity.CENTER; visibility = View.GONE
            fila.addView(this, LinearLayout.LayoutParams(px(44), px(48)))
        }
        tecla(R.drawable.borrar, "Borrar") { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }.also(::repetir)
        tecla(R.drawable.enter, "Enter") { if (!sendDefaultEditorAction(true)) sendKeyChar('\n') }
        fila.setOnApplyWindowInsetsListener { v, i ->
            v.setPadding(0, 0, 0, i.getInsets(WindowInsets.Type.systemBars()).bottom)
            i
        }
        cambiar(estado)
        return fila
    }

    /** Mantener apretado borra palabras. */
    @SuppressLint("ClickableViewAccessibility")
    private fun repetir(v: View) {
        val palabra = object : Runnable { override fun run() { borrarPalabra(); hilo.postDelayed(this, 220) } }
        v.setOnLongClickListener { palabra.run(); true }
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) hilo.removeCallbacks(palabra)
            false
        }
    }

    private fun borrarPalabra() {
        val c = currentInputConnection ?: return
        val antes = c.getTextBeforeCursor(60, 0)
        if (antes.isNullOrEmpty() || !c.getSelectedText(0).isNullOrEmpty()) return sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        c.deleteSurroundingText(antes.length - antes.trimEnd().dropLastWhile { !it.isWhitespace() }.length, 0)
    }

    /** Sólo si lo dictado sigue justo antes del cursor: nunca borra otra cosa. */
    private fun deshacer() {
        val texto = ultimo ?: return avisar("No hay un dictado para deshacer")
        val c = currentInputConnection ?: return
        if (c.getTextBeforeCursor(texto.length, 0)?.toString() != texto) return avisar("El texto cambió: borralo a mano")
        c.deleteSurroundingText(texto.length, 0)
        ultimo = null
    }

    private fun cambiar(nuevo: Estado) {
        estado = nuevo
        microfono?.apply {
            setImageResource(when (nuevo) { Estado.GRABANDO -> R.drawable.parar; Estado.FALLO -> R.drawable.reintentar; else -> R.drawable.microfono })
            contentDescription = when (nuevo) { Estado.LISTO -> "Dictar"; Estado.GRABANDO -> "Terminar y transcribir"; Estado.TRANSCRIBIENDO -> "Transcribiendo"; Estado.FALLO -> "Reintentar" }
            background = GradientDrawable().apply {
                cornerRadius = px(24).toFloat()
                setColor((when (nuevo) { Estado.GRABANDO -> 0xFFD93025; Estado.FALLO -> 0xFFB26A00; else -> 0xFF1F6FEB }).toInt())
            }
            alpha = if (nuevo == Estado.TRANSCRIBIENDO) .4f else 1f
            keepScreenOn = nuevo == Estado.GRABANDO // Con la pantalla apagada Android corta el micrófono.
        }
        izquierda?.apply {
            setImageResource(if (nuevo == Estado.LISTO) R.drawable.deshacer else R.drawable.cerrar)
            contentDescription = when (nuevo) { Estado.LISTO -> "Deshacer el dictado"; Estado.FALLO -> "Descartar el audio"; else -> "Cancelar" }
        }
        tiempo?.visibility = if (nuevo == Estado.GRABANDO) View.VISIBLE else View.GONE
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (esClave(info.inputType)) volver() // Con una fila no se puede escribir una contraseña.
    }

    override fun onWindowShown() { super.onWindowShown(); hilo.removeCallbacks(alSalir); aLaVista = true }
    override fun onWindowHidden() { super.onWindowHidden(); aLaVista = false; hilo.postDelayed(alSalir, 700) }

    /** Escondida, Android corta el micrófono. La espera es porque al pasar de un campo a otro se esconde y vuelve. */
    private val alSalir = Runnable { if (estado == Estado.GRABANDO) terminar() }

    private fun volver() { if (!switchToPreviousInputMethod()) getSystemService(InputMethodManager::class.java).showInputMethodPicker() }

    private fun avisar(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun esClave(tipo: Int): Boolean {
        val variante = tipo and InputType.TYPE_MASK_VARIATION
        return when (tipo and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> variante == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variante == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || variante == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variante == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private companion object {
        const val SILENCIO = 300 // De 32767.
        const val COLA = 20
    }
}
