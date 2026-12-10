package com.example.talki

import android.content.Context

// Guarda en el móvil qué pictogramas ha ocultado el cuidador (por el nombre de su imagen).
object Ocultos {

    private const val PREFS = "talki_prefs"
    private const val CLAVE = "ocultos"

    private fun leer(context: Context): MutableSet<String> {
        val prefs = Perfiles.prefs(context)
        return HashSet(prefs.getStringSet(CLAVE, emptySet()) ?: emptySet())
    }

    private fun guardar(context: Context, ocultos: Set<String>) {
        Perfiles.prefs(context)
            .edit()
            .putStringSet(CLAVE, ocultos)
            .apply()
    }

    fun estaOculto(context: Context, imagen: String): Boolean {
        return leer(context).contains(imagen)
    }

    fun ocultar(context: Context, imagen: String, oculto: Boolean) {
        val ocultos = leer(context)
        if (oculto) ocultos.add(imagen) else ocultos.remove(imagen)
        guardar(context, ocultos)
    }

    // Vuelve a mostrar todos los pictogramas
    fun restablecer(context: Context) {
        guardar(context, emptySet())
    }
}