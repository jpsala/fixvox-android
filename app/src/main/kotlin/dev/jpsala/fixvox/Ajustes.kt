package dev.jpsala.fixvox

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread

/** La única pantalla: si está lista, un lugar para probar, y los tres pasos. */
class Ajustes : Activity() {
    private lateinit var estado: TextView
    private lateinit var detalle: TextView
    private lateinit var prueba: EditText
    private lateinit var estadoClave: TextView
    private lateinit var microfono: Button
    private lateinit var teclado: Button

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
        prueba = EditText(this).apply { hint = "Probalo: tocá acá y dictá"; minLines = 3; col.addView(this) }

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
        texto("3. Teclado", true)
        texto("Activá «Fixvox Barra» en la lista de Android. Es un teclado de una fila: volver, deshacer dictado, micrófono, borrar y Enter.")
        teclado = boton("") { abrirAparte(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        texto("Para ponerla mientras escribís en Gboard, mantené apretada la barra espaciadora y elegí «Fixvox Barra». En otros teclados, usá la tecla 🌐. Queda puesta hasta que toques ⌨ en la barra.")
        boton("Elegir teclado ahora") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }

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
    override fun onWindowFocusChanged(si: Boolean) { super.onWindowFocusChanged(si); if (si) refrescar() }
    override fun onRequestPermissionsResult(c: Int, p: Array<String>, r: IntArray) = refrescar()

    private fun refrescar() {
        microfono.text = if (tieneMicrofono()) "✓ Permitido" else "Permitir"
        val rechazada = Clave.rechazada(this)
        if (rechazada) estadoClave.text = "Groq no aceptó la clave: guardá otra"
        val clave = Clave.leer(this) != null && !rechazada
        val activo = getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == packageName }
        teclado.text = if (activo) "✓ Activado" else "Activar"
        val listo = clave && tieneMicrofono() && activo
        estado.text = if (listo) "✓ Listo para dictar" else "Falta configurar"
        detalle.text = if (listo) "Poné la barra desde cualquier campo de texto." else "Completá lo que falta en los tres pasos."
        ver(prueba, listo)
    }

    private fun ver(v: View, si: Boolean) { v.visibility = if (si) View.VISIBLE else View.GONE }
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
