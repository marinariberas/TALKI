package com.example.talki

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

// Ajustes relacionados con la pantalla: columnas, pantalla encendida y bordes.
object Pantalla {

    private const val PREFS = "talki_prefs"
    private const val K_ENCENDIDA = "pantalla_encendida"

    // Calcula cuántas columnas caben según el tamaño y la orientación de la pantalla
    // y el tamaño de tarjeta elegido en Accesibilidad.
    // panelLateralDp: ancho de la columna lateral del diseño horizontal
    // (200 en la pantalla principal y 150 en la de pictogramas).
    fun columnas(context: Context, panelLateralDp: Int): Int {
        val config = context.resources.configuration
        val apaisado = config.orientation == Configuration.ORIENTATION_LANDSCAPE
        val disponible = config.screenWidthDp - if (apaisado) panelLateralDp else 0
        return (disponible / Tamanos.anchoTarjetaDp(context)).toInt().coerceIn(1, 6)
    }

    // ¿Está activada la opción de mantener la pantalla encendida? (por defecto, sí)
    fun encendidaActiva(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(K_ENCENDIDA, true)
    }

    fun guardarEncendida(context: Context, valor: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(K_ENCENDIDA, valor)
            .apply()
    }

    // Pone o quita la marca que impide que la pantalla se apague
    fun aplicarEncendida(activity: Activity) {
        if (encendidaActiva(activity)) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Deja un margen igual al de las barras del sistema (hora, botones de navegación,
    // cámara frontal) para que no tapen los botones de la app.
    // Si conTeclado es true, también deja espacio para el teclado cuando está abierto
    // (solo hace falta en las pantallas donde se escribe).
    // Hay que llamarla justo después de setContentView.
    fun ajustarBordes(activity: Activity, conTeclado: Boolean = true) {
        val raiz = activity.findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(raiz) { vista, insets ->
            var tipos = WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            if (conTeclado) tipos = tipos or WindowInsetsCompat.Type.ime()

            val bordes = insets.getInsets(tipos)
            vista.setPadding(bordes.left, bordes.top, bordes.right, bordes.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(raiz)
    }
}