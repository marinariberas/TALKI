package com.example.talki

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Gestiona el PIN del modo cuidador.
// El PIN nunca se guarda en claro: se guarda su "hash" (PBKDF2 con una sal aleatoria).
// Tras varios fallos seguidos, el acceso se bloquea unos segundos.
// No hay ningún PIN escrito en el código: lo crea el cuidador la primera vez.
object Pin {

    private const val PREFS = "talki_prefs"
    private const val K_HASH = "pin_hash"
    private const val K_SAL = "pin_sal"
    private const val K_ANTIGUO = "pin"            // formato antiguo, en texto
    private const val K_FALLOS = "pin_fallos"
    private const val K_BLOQUEO = "pin_bloqueado_hasta"

    private const val MAX_FALLOS = 5
    private const val SEGUNDOS_BLOQUEO = 30
    private const val ITERACIONES = 10_000

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Hash ----------

    private fun calcularHash(pin: String, sal: ByteArray): String {
        val especificacion = PBEKeySpec(pin.toCharArray(), sal, ITERACIONES, 256)
        val clave = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(especificacion)
            .encoded
        return Base64.encodeToString(clave, Base64.NO_WRAP)
    }

    private fun comprobarPin(context: Context, intento: String): Boolean {
        val datos = prefs(context)
        val hashGuardado = datos.getString(K_HASH, null)
        val salGuardada = datos.getString(K_SAL, null)

        // PIN guardado con el formato nuevo
        if (hashGuardado != null && salGuardada != null) {
            val calculado = calcularHash(intento, Base64.decode(salGuardada, Base64.NO_WRAP))
            // Comparación que tarda lo mismo acierte o falle
            return MessageDigest.isEqual(calculado.toByteArray(), hashGuardado.toByteArray())
        }

        // PIN antiguo guardado como texto: si acierta, se convierte al formato nuevo
        val antiguo = datos.getString(K_ANTIGUO, null)
        if (antiguo != null) {
            if (intento == antiguo) {
                cambiar(context, intento)
                return true
            }
            return false
        }

        // Todavía no se ha elegido ningún PIN
        return false
    }

    // ---------- Intentos y bloqueo ----------

    // Segundos que faltan para poder volver a intentarlo (0 si no está bloqueado)
    fun segundosBloqueado(context: Context): Int {
        val hasta = prefs(context).getLong(K_BLOQUEO, 0L)
        val faltan = hasta - System.currentTimeMillis()
        return if (faltan > 0) ((faltan + 999) / 1000).toInt() else 0
    }

    private fun fallos(context: Context): Int = prefs(context).getInt(K_FALLOS, 0)

    private fun registrarFallo(context: Context) {
        val total = fallos(context) + 1
        val editor = prefs(context).edit()
        if (total >= MAX_FALLOS) {
            editor.putInt(K_FALLOS, 0)
            editor.putLong(K_BLOQUEO, System.currentTimeMillis() + SEGUNDOS_BLOQUEO * 1000L)
        } else {
            editor.putInt(K_FALLOS, total)
        }
        editor.apply()
    }

    private fun reiniciarFallos(context: Context) {
        prefs(context).edit().putInt(K_FALLOS, 0).putLong(K_BLOQUEO, 0L).apply()
    }

    // ---------- Lo que usa el resto de la app ----------

    // ¿Ya hay un PIN elegido por el cuidador?
    fun haElegidoPin(context: Context): Boolean {
        val datos = prefs(context)
        val nuevo = datos.getString(K_HASH, null) != null && datos.getString(K_SAL, null) != null
        return nuevo || datos.getString(K_ANTIGUO, null) != null
    }

    // PIN demasiado fácil de adivinar (0000, 1111, 1234...)
    fun esDebil(pin: String): Boolean {
        if (pin.isEmpty()) return true
        if (pin.all { it == pin[0] }) return true
        return pin == "1234" || pin == "4321" || pin == "0123"
    }

    fun esCorrecto(context: Context, intento: String): Boolean {
        if (segundosBloqueado(context) > 0) return false

        val correcto = comprobarPin(context, intento)
        if (correcto) reiniciarFallos(context) else registrarFallo(context)
        return correcto
    }

    // Mensaje para mostrar cuando el PIN no ha sido correcto
    fun mensajeFallo(context: Context): String {
        val segundos = segundosBloqueado(context)
        if (segundos > 0) {
            return context.getString(R.string.pin_bloqueado, segundos)
        }
        val restantes = MAX_FALLOS - fallos(context)
        return if (restantes == 1) {
            context.getString(R.string.pin_incorrecto_uno)
        } else {
            context.getString(R.string.pin_incorrecto_varios, restantes)
        }
    }

    fun cambiar(context: Context, nuevoPin: String) {
        val sal = ByteArray(16)
        SecureRandom().nextBytes(sal)

        prefs(context).edit()
            .putString(K_SAL, Base64.encodeToString(sal, Base64.NO_WRAP))
            .putString(K_HASH, calcularHash(nuevoPin, sal))
            .remove(K_ANTIGUO)          // borra el PIN antiguo guardado en texto
            .putInt(K_FALLOS, 0)
            .putLong(K_BLOQUEO, 0L)
            .apply()
    }
}