package com.example.talki

import android.content.Context

// Recuerda si ya se ha enseñado la pantalla de bienvenida.
object Inicio {

    private const val PREFS = "talki_prefs"
    private const val K_BIENVENIDA = "bienvenida_vista"

    fun bienvenidaVista(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(K_BIENVENIDA, false)
    }

    fun marcarBienvenidaVista(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(K_BIENVENIDA, true)
            .apply()
    }
}