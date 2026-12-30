package dev.jpsala.fixvox

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.concurrent.thread

/** La única pantalla: si anda, un lugar para probar, los tres pasos y el aspecto. */
class Ajustes : Activity() {
    private val hilo = Handler(Looper.getMainLooper())
    private lateinit var estado: TextView
    private lateinit var detalle: TextView
    private lateinit var reactivar: Button
    private lateinit var prueba: EditText
    private lateinit var estadoClave: TextView
    private lateinit var microfono: Button
    private lateinit var accesibilidad: Button

    override fun onCreate(guardado: Bundle?) {
        super.onCreate(guardado)
        val m = (20 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(m, m, m, m) }
        fun texto(t: String, grande: Boolean = false) = TextView(this).apply {
            text = t; textSize = if (grande) 20f else 15f; setPadding(0, if (grande) m else 0, 0, m / 3); col.addView(this)
        }
        fun boton(t: String, hacer: () -> Unit) = Button(this).apply { text = t; isAllCaps = false; setOnClickListener { hacer() }; col.addView(this) }

        estado = texto("", true).apply { textSize = 24f }
        detalle = texto("")
        reactivar = boton("Abrir Accesibilidad", ::abrirAccesibilidad)
        prueba = EditText(this).apply { hint = "Probalo: tocá acá y después el micrófono"; minLines = 3; col.addView(this) }

        texto("1. Clave de Groq", true)
        estadoClave = texto("")
        val campo = EditText(this).apply {
            hint = "gsk_…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            col.addView(this)
        }
        boton("Guardar y comprobar") {
            val clave = campo.text.toString().trim()
            if (clave.isNotEmpty()) { campo.text.clear(); comprobar(clave) }
        }
        boton("Crear una clave en Groq") { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) }

        texto("2. Micrófono", true)
        microfono = boton("") {
            if (tieneMicrofono() || !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) && yaPidio) {
                abrirAparte(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } else {
                yaPidio = true
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            }
        }
        texto("3. Accesibilidad", true)
        texto(getString(R.string.descripcion) + " En la lista, elegí «Fixvox · dictado».")
        accesibilidad = boton("", ::abrirAccesibilidad)
        if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)) { // También Redmi y POCO.
            texto("En Xiaomi, Redmi y POCO activá además el inicio automático de Fixvox: Ajustes → Aplicaciones → Administrar aplicaciones → Inicio automático en segundo plano. Sin eso, al limpiar las apps recientes el micrófono desaparece y no vuelve.")
        }

        texto("Barra (de prueba)", true)
        texto("Mantené apretado el micrófono para cambiar el teclado por una barra con deshacer, micrófono, borrar y Enter. Mantenelo de nuevo para volver. La primera vez, activá «Fixvox · barra».")
        boton("Activar la barra") { abrirAparte(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }

        texto("Iconito", true)
        val lado = (72 * resources.displayMetrics.density).toInt()
        val muestra = ImageView(this).apply {
            setImageResource(R.drawable.microfono)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF1F6FEB.toInt()) }
        }
        col.addView(FrameLayout(this).apply { addView(muestra) }, LinearLayout.LayoutParams(-1, lado))
        val datos = Burbuja.datos(this)
        fun mostrar() {
            val t = (Burbuja.tamano(datos) * resources.displayMetrics.density).toInt()
            muestra.layoutParams = FrameLayout.LayoutParams(t, t, Gravity.CENTER)
            muestra.setPadding(t / 4, t / 4, t / 4, t / 4)
            muestra.alpha = 1 - Burbuja.transparencia(datos) / 100f
        }
        fun barra(nombre: String, desde: Int, hasta: Int, cual: String, valor: Int, unidad: String) {
            val rotulo = texto("")
            SeekBar(this).apply {
                min = desde; max = hasta; progress = valor
                setPadding(m, m / 3, m, m)
                fun rotular(v: Int) { rotulo.text = "$nombre: $v$unidad"; contentDescription = nombre }
                rotular(valor)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(b: SeekBar, v: Int, persona: Boolean) {
                        if (!persona) return
                        rotular(v)
                        datos.edit().putInt(cual, v).apply()
                        mostrar()
                    }
                    override fun onStartTrackingTouch(b: SeekBar) = Unit
                    override fun onStopTrackingTouch(b: SeekBar) = Unit
                })
                col.addView(this)
            }
        }
        barra("Tamaño", 36, 72, Burbuja.TAMANO, Burbuja.tamano(datos), "")
        barra("Transparencia en reposo", 0, 80, Burbuja.TRANSPARENCIA, Burbuja.transparencia(datos), " %")
        mostrar()

        // El margen va afuera: al achicarse, el ScrollView solo deja a la vista el campo activo.
        val vista = FrameLayout(this).apply { addView(ScrollView(context).apply { addView(col) }) }
        vista.setOnApplyWindowInsetsListener { v, i ->
            val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(vista)
        val clara = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        val barra = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        window.insetsController?.setSystemBarsAppearance(if (clara) barra else 0, barra)
        estadoClave.text = if (Clave.leer(this) != null) "✓ Guardada" else "Falta"
    }

    private var yaPidio = false

    override fun onResume() {
        super.onResume()
        Dictado.alConectar = ::refrescar
        esperando = true // Recién abierta la app, Android puede estar conectando el servicio.
        refrescar()
        hilo.postDelayed(rendirse, 2_000)
    }

    override fun onPause() {
        Dictado.alConectar = null
        hilo.removeCallbacks(rendirse)
        super.onPause()
    }

    private var esperando = false
    private val rendirse = Runnable { esperando = false; refrescar() }

    override fun onRequestPermissionsResult(c: Int, p: Array<String>, r: IntArray) = refrescar()

    private fun refrescar() {
        microfono.text = if (tieneMicrofono()) "✓ Permitido" else "Permitir"
        val rechazada = Clave.rechazada(this)
        if (rechazada) estadoClave.text = "Groq no aceptó la clave: guardá otra"
        val clave = Clave.leer(this) != null && !rechazada
        val servicio = ComponentName(this, Dictado::class.java)
        val activos = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val habilitado = activos.split(':').any { ComponentName.unflattenFromString(it) == servicio }
        val anda = Dictado.conectado
        val caido = habilitado && !anda && !esperando
        accesibilidad.text = when { anda -> "✓ Activada"; caido -> "Detenida: apagala y volvé a prenderla"; habilitado -> "Comprobando…"; else -> "Activar" }

        val listo = clave && tieneMicrofono() && anda
        estado.text = when {
            caido -> "Android detuvo Fixvox"
            listo -> "✓ Listo para dictar"
            habilitado && !anda -> "Comprobando…"
            else -> "Falta configurar"
        }
        detalle.text = when {
            caido -> "Por eso no aparece el micrófono, aunque Accesibilidad figure activada. Abrila, entrá en «Fixvox · dictado», apagalo y volvé a prenderlo."
            listo -> "El micrófono aparece al tocar un campo de texto, en cualquier app."
            habilitado && !anda -> ""
            else -> "Completá lo que falta en los tres pasos."
        }
        ver(reactivar, caido)
        ver(prueba, listo)
        // Limpiar las apps recientes puede matar el servicio. Mientras se configura sí conviene poder volver desde ahí.
        getSystemService(ActivityManager::class.java).appTasks.forEach { it.setExcludeFromRecents(listo) }
    }

    private fun ver(v: View, si: Boolean) { v.visibility = if (si) View.VISIBLE else View.GONE }
    private fun abrirAccesibilidad() = abrirAparte(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    /** En su propia tarea: si no, al salir desde ahí el ícono de Fixvox vuelve a abrir los ajustes de Android. */
    private fun abrirAparte(i: Intent) = startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun tieneMicrofono() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun comprobar(clave: String) {
        Clave.guardar(this, clave)
        estadoClave.text = "Comprobando…"
        thread {
            val error = runCatching { Groq(clave).probar() }.exceptionOrNull()
            runOnUiThread {
                if (error is Groq.Rechazo) Clave.anotar(this, true)
                estadoClave.text = if (error == null) "✓ Guardada y funciona" else "Guardada, pero: ${error.message}"
                refrescar()
            }
        }
    }
}
