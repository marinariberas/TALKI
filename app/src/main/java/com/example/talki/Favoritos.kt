package com.example.talki

import android.content.Context

// Guarda en el móvil qué pictogramas son favoritos (por el nombre de su imagen).
object Favoritos {

    private const val PREFS = "talki_prefs"
    private const val CLAVE = "favoritos"

    private fun leer(context: Context): MutableSet<String> {
        val prefs = Perfiles.prefs(context)
        return HashSet(prefs.getStringSet(CLAVE, emptySet()) ?: emptySet())
    }

    fun esFavorito(context: Context, imagen: String): Boolean {
        return leer(context).contains(imagen)
    }

    // Si no era favorito lo añade, y si lo era lo quita.
    // Devuelve true si ahora ES favorito, false si se ha quitado.
    fun alternar(context: Context, imagen: String): Boolean {
        val favoritos = leer(context)
        val ahoraEsFavorito = if (favoritos.contains(imagen)) {
            favoritos.remove(imagen)
            false
        } else {
            favoritos.add(imagen)
            true
        }
        Perfiles.prefs(context)
            .edit()
            .putStringSet(CLAVE, favoritos)
            .apply()
        return ahoraEsFavorito
    }
}