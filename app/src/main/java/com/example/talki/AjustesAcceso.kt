package com.example.talki

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View

// Ajustes de accesibilidad al tocar: pausa entre pulsaciones y vibración.
object AjustesAcceso {

    private const val TAG = "TALKI"
    private const val PREFS = "talki_prefs"
    private const val K_PAUSA = "acceso_pausa_ms"
    private const val K_VIBRAR = "acceso_vibrar"

    // Momento de la última pulsación aceptada (se comparte entre todas las pantallas)
    private var ultimoToque = 0L

    private fun prefs(context: Context) =
        Perfiles.prefs(context)

    // ---------- Pausa entre pulsaciones ----------

    // Milisegundos que tienen que pasar entre dos pulsaciones (0 = sin pausa)
    fun pausaMs(context: Context): Long = prefs(context).getLong(K_PAUSA, 0L)

    fun guardarPausaMs(context: Context, valor: Long) {
        prefs(context).edit().putLong(K_PAUSA, valor).apply()
    }

    // Dice si una pulsación debe aceptarse o ignorarse por haber llegado demasiado pronto
    fun aceptarToque(context: Context): Boolean {
        val pausa = pausaMs(context)
        val ahora = SystemClock.elapsedRealtime()
        if (pausa > 0 && ahora - ultimoToque < pausa) return false
        ultimoToque = ahora
        return true
    }

    // ---------- Vibración ----------

    // ¿Está activada la vibración al pulsar? (por defecto, sí)
    fun vibrarActivo(context: Context): Boolean = prefs(context).getBoolean(K_VIBRAR, true)

    fun guardarVibrar(context: Context, valor: Boolean) {
        prefs(context).edit().putBoolean(K_VIBRAR, valor).apply()
    }

    // Hace vibrar un poco al pulsar. No necesita ningún permiso, y depende de que
    // el móvil tenga activada la vibración al tocar.
    fun vibrar(context: Context, vista: View) {
        if (!vibrarActivo(context)) return
        try {
            vista.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        } catch (e: Exception) {
            Log.w(TAG, "No se ha podido vibrar", e)
        }
    }
}