package dev.jpsala.fixvox

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Un teclado de una sola fila para cuando se dicta. Graba y transcribe [Dictado]; acá sólo hay teclas. */
class Barra : InputMethodService() {
    private val hilo = Handler(Looper.getMainLooper())
    private var izquierda: ImageView? = null
    private var microfono: ImageView? = null
    private var tiempo: TextView? = null
    var aLaVista = false
        private set

    /** Para dictar en este campo; null si no se está escribiendo en ninguno. */
    val conexion get() = if (aLaVista) currentInputConnection else null

    override fun onCreate() { super.onCreate(); actual = this }
    override fun onDestroy() {
        hilo.removeCallbacksAndMessages(null)
        aLaVista = false
        if (actual === this) actual = null
        super.onDestroy()
    }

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
        izquierda = tecla(R.drawable.deshacer, "Deshacer el dictado") {
            if (Dictado.actual?.enCurso == true) Dictado.actual?.cerrar() else deshacer()
        }
        microfono = tecla(R.drawable.microfono, "Dictar") {
            Dictado.actual?.tocar() ?: run {
                avisar("Fixvox está detenido: revisá Accesibilidad")
                startActivity(Intent(this, Ajustes::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        microfono?.setOnLongClickListener { volver(); true }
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
        Dictado.actual?.let { mostrar(it.estado) }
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
        val ultimo = Dictado.actual?.ultimo ?: return avisar("No hay un dictado para deshacer")
        val c = currentInputConnection ?: return
        if (c.getTextBeforeCursor(ultimo.length, 0)?.toString() != ultimo) return avisar("El texto cambió: borralo a mano")
        c.deleteSurroundingText(ultimo.length, 0)
        Dictado.actual?.ultimo = null
    }

    fun mostrar(e: Estado) {
        microfono?.apply {
            setImageResource(when (e) { Estado.GRABANDO -> R.drawable.parar; Estado.FALLO -> R.drawable.reintentar; else -> R.drawable.microfono })
            contentDescription = when (e) { Estado.LISTO -> "Dictar"; Estado.GRABANDO -> "Terminar y transcribir"; Estado.TRANSCRIBIENDO -> "Transcribiendo"; Estado.FALLO -> "Reintentar" }
            background = GradientDrawable().apply {
                cornerRadius = px(24).toFloat()
                setColor((when (e) { Estado.GRABANDO -> 0xFFD93025; Estado.FALLO -> 0xFFB26A00; else -> 0xFF1F6FEB }).toInt())
            }
            alpha = if (e == Estado.TRANSCRIBIENDO) .4f else 1f
        }
        izquierda?.apply {
            setImageResource(if (e == Estado.LISTO) R.drawable.deshacer else R.drawable.cerrar)
            contentDescription = when (e) { Estado.LISTO -> "Deshacer el dictado"; Estado.FALLO -> "Descartar el audio"; else -> "Cancelar" }
        }
        tiempo?.visibility = if (e == Estado.GRABANDO) View.VISIBLE else View.GONE
    }

    fun segundos(s: Int) { tiempo?.text = "%d:%02d".format(s / 60, s % 60) }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (esClave(info.inputType)) volver() // Con una fila no se puede escribir una contraseña.
    }

    override fun onWindowShown() {
        super.onWindowShown()
        hilo.removeCallbacks(alSalir)
        aLaVista = true
        Dictado.actual?.let { mostrar(it.estado); it.revisarCampo() }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        aLaVista = false
        Dictado.actual?.revisarCampo()
        hilo.postDelayed(alSalir, 1_000) // Al pasar de un campo a otro se esconde y vuelve.
    }

    /** La barra se elige cada vez: al salir del campo queda el teclado de siempre. */
    private val alSalir = Runnable { volver() }

    private fun volver() {
        val previo = previo(this)
        val puesto = getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.id == previo }
        if (puesto) switchInputMethod(previo) else if (!switchToPreviousInputMethod()) {
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
    }

    private fun avisar(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        var actual: Barra? = null
            private set
        private fun datos(c: Context) = c.getSharedPreferences("barra", Context.MODE_PRIVATE)
        fun previo(c: Context): String? = datos(c).getString("previo", null)
        fun recordar(c: Context, teclado: String) = datos(c).edit().putString("previo", teclado).apply()

        fun esClave(tipo: Int): Boolean {
            val variante = tipo and InputType.TYPE_MASK_VARIATION
            return when (tipo and InputType.TYPE_MASK_CLASS) {
                InputType.TYPE_CLASS_TEXT -> variante == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variante == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || variante == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                InputType.TYPE_CLASS_NUMBER -> variante == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else -> false
            }
        }
    }
}
