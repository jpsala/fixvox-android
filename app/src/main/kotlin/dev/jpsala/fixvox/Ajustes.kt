package dev.jpsala.fixvox

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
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

/** La única pantalla: tres pasos y un lugar para probar. */
class Ajustes : Activity() {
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
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } else {
                yaPidio = true
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            }
        }
        texto("3. Accesibilidad", true)
        texto(getString(R.string.descripcion) + " En la lista, elegí «Fixvox · dictado».")
        accesibilidad = boton("") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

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

        texto("Probalo acá", true)
        EditText(this).apply { hint = "Tocá acá y después el micrófono"; minLines = 3; col.addView(this) }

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

    override fun onResume() { super.onResume(); refrescar() }
    override fun onRequestPermissionsResult(c: Int, p: Array<String>, r: IntArray) = refrescar()

    private fun refrescar() {
        microfono.text = if (tieneMicrofono()) "✓ Permitido" else "Permitir"
        val servicio = ComponentName(this, Dictado::class.java)
        val activos = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        accesibilidad.text = if (activos.split(':').any { ComponentName.unflattenFromString(it) == servicio }) "✓ Activada" else "Activar"
    }

    private fun tieneMicrofono() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun comprobar(clave: String) {
        Clave.guardar(this, clave)
        estadoClave.text = "Comprobando…"
        thread {
            val error = runCatching { Groq(clave).probar() }.exceptionOrNull()
            runOnUiThread { estadoClave.text = if (error == null) "✓ Guardada y funciona" else "Guardada, pero: ${error.message}" }
        }
    }
}
