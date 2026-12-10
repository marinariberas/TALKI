package com.example.talki

import android.content.Context

// Ajustes de voz que elige el cuidador. La velocidad y el tono valen para todos los
// idiomas; la voz elegida se guarda aparte para cada uno.
object AjustesVoz {

    private const val PREFS = "talki_prefs"
    private const val K_VELOCIDAD = "voz_velocidad"
    private const val K_TONO = "voz_tono"
    private const val K_VOZ = "voz_nombre"
    private const val K_CONJUGAR = "voz_conjugar"
    private const val K_ARTICULOS = "voz_articulos"

    const val NORMAL = 1.0f

    private fun prefs(context: Context) =
        Perfiles.prefs(context)

    private fun claveVoz(idioma: String) = "${K_VOZ}_$idioma"

    fun velocidad(context: Context): Float = prefs(context).getFloat(K_VELOCIDAD, NORMAL)
    fun tono(context: Context): Float = prefs(context).getFloat(K_TONO, NORMAL)

    // ¿Se mejora la gramática al hablar? (por defecto, sí)
    fun conjugar(context: Context): Boolean = prefs(context).getBoolean(K_CONJUGAR, true)

    // Artículos: 0 = ninguno (por defecto), 1 = el / la, 2 = un / una
    fun articulos(context: Context): Int = prefs(context).getInt(K_ARTICULOS, 0)

    // Nombre interno de la voz elegida para el idioma actual. Vacío = la predeterminada.
    fun voz(context: Context): String {
        val idioma = Idioma.codigo(context)
        val datos = prefs(context)
        val guardada = datos.getString(claveVoz(idioma), null)
        if (guardada != null) return guardada
        // Las voces elegidas antes de existir los idiomas eran de español
        return if (idioma == "es") datos.getString(K_VOZ, "") ?: "" else ""
    }

    fun guardarVelocidad(context: Context, valor: Float) {
        prefs(context).edit().putFloat(K_VELOCIDAD, valor).apply()
    }

    fun guardarTono(context: Context, valor: Float) {
        prefs(context).edit().putFloat(K_TONO, valor).apply()
    }

    fun guardarConjugar(context: Context, valor: Boolean) {
        prefs(context).edit().putBoolean(K_CONJUGAR, valor).apply()
    }

    fun guardarArticulos(context: Context, valor: Int) {
        prefs(context).edit().putInt(K_ARTICULOS, valor).apply()
    }

    fun guardarVoz(context: Context, nombre: String) {
        prefs(context).edit().putString(claveVoz(Idioma.codigo(context)), nombre).apply()
    }

    fun restablecer(context: Context) {
        val editor = prefs(context).edit()
        editor.remove(K_VELOCIDAD).remove(K_TONO).remove(K_VOZ)
            .remove(K_CONJUGAR).remove(K_ARTICULOS)
        for (idioma in Idioma.DISPONIBLES) editor.remove(claveVoz(idioma))
        editor.apply()
    }
}