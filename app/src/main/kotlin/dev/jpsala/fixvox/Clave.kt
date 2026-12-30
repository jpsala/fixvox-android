package dev.jpsala.fixvox

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** La clave de Groq, cifrada con una llave que no sale del teléfono. */
object Clave {
    private const val ALIAS = "groq"
    private const val RECHAZADA = "rechazada"
    private fun datos(c: Context) = c.getSharedPreferences("clave", Context.MODE_PRIVATE)

    private fun llave(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
            generateKey()
        }
    }

    fun guardar(c: Context, valor: String) {
        val cifra = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, llave()) }
        val todo = cifra.iv + cifra.doFinal(valor.toByteArray())
        datos(c).edit().putString(ALIAS, Base64.encodeToString(todo, Base64.NO_WRAP)).remove(RECHAZADA).apply()
    }

    /** Sólo si Groq la rechazó: sin conexión no se sabe. */
    fun rechazada(c: Context) = datos(c).getBoolean(RECHAZADA, false)
    fun anotar(c: Context, rechazo: Boolean) = datos(c).edit().putBoolean(RECHAZADA, rechazo).apply()

    fun leer(c: Context): String? = runCatching {
        val todo = Base64.decode(datos(c).getString(ALIAS, null) ?: return null, Base64.NO_WRAP)
        val cifra = Cipher.getInstance("AES/GCM/NoPadding")
        cifra.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, todo, 0, 12))
        String(cifra.doFinal(todo, 12, todo.size - 12))
    }.getOrNull()
}
