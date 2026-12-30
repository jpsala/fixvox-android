package dev.jpsala.fixvox

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import kotlin.math.abs

enum class Estado { LISTO, GRABANDO, TRANSCRIBIENDO, FALLO }
enum class Teclado { NORMAL, OCULTO, BARRA }

/** El iconito flotante. Sólo dibuja y avisa toques; no decide nada. */
@SuppressLint("ClickableViewAccessibility", "RtlHardcoded")
class Burbuja(private val c: Context, tocar: () -> Unit, cerrar: () -> Unit, private val teclado: (Teclado) -> Unit) {
    private val ventanas = c.getSystemService(WindowManager::class.java)
    private val datos = datos(c)
    private val dp = c.resources.displayMetrics.density
    private var izquierda = datos.getBoolean("izquierda", false)
    private var altura = datos.getFloat("altura", .42f) // Proporción: sirve también al girar la pantalla.
    private var puesta = false

    private val icono = ImageView(c)
    private val espera = ProgressBar(c).apply {
        indeterminateTintList = ColorStateList.valueOf(0xFFFFFFFF.toInt())
    }
    private val principal = FrameLayout(c).apply {
        elevation = 4 * dp
        addView(icono)
        addView(espera)
        setOnClickListener { tocar() }
    }
    private val tiempo = TextView(c).apply {
        setTextColor(0xFFFFFFFF.toInt())
        textSize = 14f
        gravity = Gravity.CENTER
        background = fondo(0xE6333333.toInt())
        setPadding(px(10), px(4), px(10), px(4))
    }
    private val equis = ImageView(c).apply {
        setImageResource(R.drawable.cerrar)
        background = fondo(0xE6333333.toInt())
        setPadding(px(10), px(10), px(10), px(10))
        setOnClickListener { cerrar() }
    }
    /** Con el teclado a la vista ofrece qué poner en su lugar; oculto, lo trae de vuelta. */
    private var oculto = false
    private val cambiarTeclado = ImageView(c).apply {
        setImageResource(R.drawable.teclado)
        background = fondo(0xE6333333.toInt())
        setPadding(px(9), px(9), px(9), px(9))
        contentDescription = "Cambiar el teclado"
        setOnClickListener { if (oculto) teclado(Teclado.NORMAL) else menu(opciones.visibility != View.VISIBLE) }
    }
    private val opciones: LinearLayout = LinearLayout(c).apply {
        visibility = View.GONE
        for ((nombre, cual) in listOf("Ocultar" to Teclado.OCULTO, "Barra" to Teclado.BARRA)) addView(
            TextView(c).apply {
                text = nombre
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 14f
                background = fondo(0xE6333333.toInt())
                setPadding(px(12), px(9), px(12), px(9))
                setOnClickListener { menu(false); teclado(cual) }
            },
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { setMargins(px(3), 0, px(3), 0) },
        )
    }
    private val cerrarMenu = Runnable { menu(false) }
    private val fila = LinearLayout(c).apply {
        gravity = Gravity.CENTER_VERTICAL
        clipToPadding = false
        setPadding(px(6), px(6), px(6), px(6))
    }
    private val lugar = LayoutParams(
        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT,
    ).apply { title = "Fixvox" }

    /** Los cambios de Ajustes se ven al momento. En un campo: Android sólo guarda una referencia débil. */
    private val alAjustar = SharedPreferences.OnSharedPreferenceChangeListener { _, cual ->
        if (cual == TAMANO || cual == TRANSPARENCIA) { ordenar(); transparentar(); actualizar() }
    }
    private var reposo = true

    init {
        principal.setOnTouchListener(Arrastre())
        datos.registerOnSharedPreferenceChangeListener(alAjustar)
        ordenar()
        mostrar(Estado.LISTO)
    }

    fun visible(si: Boolean) {
        if (si == puesta) return
        if (si) { ubicar(); ventanas.addView(fila, lugar) } else ventanas.removeViewImmediate(fila)
        puesta = si
    }

    fun mostrar(e: Estado) {
        icono.setImageResource(
            when (e) { Estado.GRABANDO -> R.drawable.parar; Estado.FALLO -> R.drawable.reintentar; else -> R.drawable.microfono },
        )
        principal.contentDescription = when (e) {
            Estado.LISTO -> "Dictar"
            Estado.GRABANDO -> "Terminar y transcribir"
            Estado.TRANSCRIBIENDO -> "Transcribiendo"
            Estado.FALLO -> "Reintentar"
        }
        equis.contentDescription = if (e == Estado.FALLO) "Descartar el audio" else "Cancelar"
        principal.background = fondo(
            when (e) { Estado.GRABANDO -> 0xFFD93025; Estado.FALLO -> 0xFFB26A00; else -> 0xFF1F6FEB }.toInt(),
        )
        ver(icono, e != Estado.TRANSCRIBIENDO)
        ver(espera, e == Estado.TRANSCRIBIENDO)
        ver(equis, e != Estado.LISTO)
        ver(tiempo, e == Estado.GRABANDO)
        ver(cambiarTeclado, e == Estado.LISTO || e == Estado.FALLO)
        ver(opciones, false)
        reposo = e == Estado.LISTO
        transparentar()
        // Con la pantalla apagada Android corta el micrófono.
        lugar.flags = if (e == Estado.GRABANDO) lugar.flags or LayoutParams.FLAG_KEEP_SCREEN_ON
            else lugar.flags and LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        actualizar()
    }

    fun segundos(s: Int) { tiempo.text = "%d:%02d".format(s / 60, s % 60) }

    fun tecladoOculto(si: Boolean) { oculto = si; cambiarTeclado.contentDescription = if (si) "Mostrar el teclado" else "Cambiar el teclado" }

    private fun menu(si: Boolean) {
        ver(opciones, si)
        fila.removeCallbacks(cerrarMenu)
        if (si) fila.postDelayed(cerrarMenu, 5_000)
        actualizar()
    }

    /** Sólo en reposo: grabando o con un error tiene que verse bien. */
    private fun transparentar() { principal.alpha = if (reposo) 1 - transparencia(datos) / 100f else 1f; cambiarTeclado.alpha = principal.alpha }

    fun reubicar() { ubicar(); actualizar() }

    /** El principal queda siempre contra el borde: al aparecer la ✕ no se corre de abajo del dedo. */
    private fun ordenar() {
        fila.removeAllViews()
        val tamano = tamano(datos)
        for (v in listOf(icono, espera)) px(tamano / 4).let { v.setPadding(it, it, it, it) }
        val partes = listOf(opciones to 0, cambiarTeclado to 40, equis to 40, tiempo to 0, principal to tamano)
        for ((vista, lado) in if (izquierda) partes.reversed() else partes) {
            val medida = if (lado == 0) LayoutParams.WRAP_CONTENT else px(lado)
            fila.addView(vista, LinearLayout.LayoutParams(medida, medida).apply { setMargins(px(4), 0, px(4), 0) })
        }
    }

    private fun ubicar() {
        lugar.gravity = Gravity.TOP or if (izquierda) Gravity.LEFT else Gravity.RIGHT
        lugar.x = 0
        lugar.y = (altura * alto()).toInt()
    }

    private fun alto() = ventanas.maximumWindowMetrics.bounds.height()
    private fun ancho() = ventanas.maximumWindowMetrics.bounds.width()
    private fun actualizar() { if (puesta) ventanas.updateViewLayout(fila, lugar) }
    private fun px(v: Int) = (v * dp).toInt()
    private fun ver(v: View, si: Boolean) { v.visibility = if (si) View.VISIBLE else View.GONE }
    private fun fondo(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = 100 * dp }

    companion object {
        const val TAMANO = "tamano"
        const val TRANSPARENCIA = "transparencia"
        fun datos(c: Context): SharedPreferences = c.getSharedPreferences("burbuja", Context.MODE_PRIVATE)
        fun tamano(d: SharedPreferences) = d.getInt(TAMANO, 52)
        fun transparencia(d: SharedPreferences) = d.getInt(TRANSPARENCIA, 0)
    }

    private inner class Arrastre : View.OnTouchListener {
        private val minimo = ViewConfiguration.get(c).scaledTouchSlop
        private var x0 = 0f
        private var y0 = 0f
        private var desdeX = 0
        private var desdeY = 0
        private var moviendo = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; desdeX = lugar.x; desdeY = lugar.y; moviendo = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - x0).toInt()
                    val dy = (e.rawY - y0).toInt()
                    if (abs(dx) > minimo || abs(dy) > minimo) moviendo = true
                    if (moviendo) {
                        lugar.x = (desdeX + if (izquierda) dx else -dx).coerceAtLeast(0)
                        lugar.y = (desdeY + dy).coerceIn(0, (alto() * .9f).toInt())
                        actualizar()
                    }
                }
                MotionEvent.ACTION_UP -> if (moviendo) soltar(e.rawX) else v.performClick()
                MotionEvent.ACTION_CANCEL -> if (moviendo) soltar(e.rawX)
            }
            return true
        }

        private fun soltar(x: Float) {
            moviendo = false // Reordenar saca la vista bajo el dedo y Android manda otro CANCEL.
            izquierda = x < ancho() / 2
            altura = lugar.y.toFloat() / alto()
            datos.edit().putBoolean("izquierda", izquierda).putFloat("altura", altura).apply()
            ordenar()
            reubicar()
        }
    }
}
