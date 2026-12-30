package dev.jpsala.fixvox

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** Un pedido a Groq. El mensaje de [Falla] se le muestra a la persona. */
class Groq(private val clave: String) {
    open class Falla(mensaje: String) : Exception(mensaje)
    class Rechazo : Falla("Groq no aceptó la clave")

    @Volatile private var conexion: HttpURLConnection? = null
    @Volatile private var cancelado = false

    fun cancelar() {
        cancelado = true
        conexion?.disconnect()
    }

    fun transcribir(audio: File): String {
        val corte = "fixvox-${System.nanoTime()}"
        val campos = mapOf("model" to "whisper-large-v3-turbo", "language" to "es", "temperature" to "0", "response_format" to "json")
        val antes = campos.entries.joinToString("") { (k, v) ->
            "--$corte\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n"
        } + "--$corte\r\nContent-Disposition: form-data; name=\"file\"; filename=\"dictado.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n"
        val despues = "\r\n--$corte--\r\n"
        val respuesta = pedir("/v1/audio/transcriptions") {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$corte")
            setFixedLengthStreamingMode(antes.toByteArray().size + audio.length() + despues.length)
            outputStream.use { salida ->
                salida.write(antes.toByteArray())
                audio.inputStream().use { it.copyTo(salida) }
                salida.write(despues.toByteArray())
            }
        }
        val texto = runCatching { JSONObject(respuesta).getString("text") }.getOrNull()
        return texto?.trim() ?: throw Falla("Groq contestó algo inesperado")
    }

    /** Comprueba la clave sin gastar audio. */
    fun probar() { pedir("/v1/models") {} }

    private fun pedir(ruta: String, preparar: HttpURLConnection.() -> Unit): String {
        val c = URL(BuildConfig.SERVIDOR + ruta).openConnection() as HttpURLConnection
        conexion = c
        try {
            if (cancelado) throw IOException()
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            c.setRequestProperty("Authorization", "Bearer $clave")
            c.preparar()
            when (val codigo = c.responseCode) {
                200 -> return c.inputStream.bufferedReader().use { it.readText() }
                401, 403 -> throw Rechazo()
                413 -> throw Falla("El audio es demasiado largo")
                429 -> throw Falla("Llegaste al límite de Groq. Probá en un rato")
                else -> throw Falla("Groq falló ($codigo)")
            }
        } catch (_: SocketTimeoutException) {
            throw Falla("Groq tardó demasiado")
        } catch (_: IOException) {
            throw Falla("No hay conexión con Groq")
        } finally {
            c.disconnect()
        }
    }
}
