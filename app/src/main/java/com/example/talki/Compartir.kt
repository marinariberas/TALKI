package com.example.talki

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Compartir la frase como texto. Solo funciona si el cuidador lo ha activado.
object Compartir {

    private const val TAG = "TALKI"
    private const val K_ACTIVO = "compartir_activo"

    // Por defecto desactivado, para que no se mande nada sin querer
    fun activo(context: Context): Boolean =
        Perfiles.prefs(context).getBoolean(K_ACTIVO, false)

    fun guardarActivo(context: Context, valor: Boolean) {
        Perfiles.prefs(context).edit().putBoolean(K_ACTIVO, valor).apply()
    }

    // Abre el menú de Android para elegir con qué app se envía el texto
    fun enviar(activity: AppCompatActivity, texto: String) {
        if (texto.isBlank()) return

        // Con la app bloqueada, Android no deja abrir otras aplicaciones
        if (Bloqueo.activo(activity)) {
            Toast.makeText(activity, R.string.compartir_bloqueado, Toast.LENGTH_LONG).show()
            return
        }

        val intento = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        try {
            activity.startActivity(
                Intent.createChooser(intento, activity.getString(R.string.compartir_titulo))
            )
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No hay ninguna app para compartir", e)
            Toast.makeText(activity, R.string.compartir_sin_app, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.w(TAG, "No se ha podido compartir", e)
            Toast.makeText(activity, R.string.compartir_sin_app, Toast.LENGTH_LONG).show()
        }
    }
}