package com.example.talki

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

// Detecta si una frase es una pregunta ("¿Quién?", "¿Dónde está?", "¿Por qué?", el signo
// de interrogación...) para que la voz use la entonación de pregunta.
// Las palabras interrogativas se definen en assets/gramatica.json.
object Preguntas {

    private const val TAG = "TALKI"

    private class Datos(val claves: Set<String>, val nombres: Set<String>)

    private var datos: Datos? = null

    private fun conjuntoDe(array: JSONArray?): Set<String> {
        if (array == null) return emptySet()
        return (0 until array.length()).map { array.getString(it) }.toSet()
    }

    private fun cargar(context: Context): Datos {
        datos?.let { return it }

        var claves: Set<String> = emptySet()
        var nombres: Set<String> = emptySet()
        try {
            val json = context.assets.open("gramatica.json").bufferedReader().use { it.readText() }
            val bloque: JSONObject? = JSONObject(json).optJSONObject("preguntas")
            if (bloque != null) {
                claves = conjuntoDe(bloque.optJSONArray("claves"))
                nombres = conjuntoDe(bloque.optJSONArray("nombres"))
            }
        } catch (e: Exception) {
            // Si el archivo falla, no se cambia nada y la app sigue funcionando
            Log.e(TAG, "No se han podido leer las palabras interrogativas", e)
        }

        val nuevos = Datos(claves, nombres)
        datos = nuevos
        return nuevos
    }

    // Quita los signos de apertura y cierre de una palabra: "¿Dónde está?" -> "Dónde está"
    fun sinSignos(texto: String): String {
        return texto.replace("¿", "").replace("?", "").replace("¡", "").replace("!", "").trim()
    }

    // Sin tildes ni mayúsculas ni signos: "¿Cuándo?" -> "cuando"
    private fun normalizar(texto: String): String {
        return Normalizer.normalize(sinSignos(texto), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()
            .trim()
    }

    // ¿Es una palabra interrogativa? Se reconoce por su imagen o por su nombre
    // (así también valen los pictogramas propios llamados "Cuándo", "Cómo"...).
    private fun esMarca(d: Datos, pictograma: Pictograma): Boolean {
        return pictograma.imagen in d.claves || normalizar(pictograma.nombre) in d.nombres
    }

    // ¿La frase es una pregunta? (Va con la casilla "Mejorar la gramática al hablar")
    fun esPregunta(context: Context, items: List<Pictograma>): Boolean {
        if (items.isEmpty() || !AjustesVoz.conjugar(context)) return false
        val d = cargar(context)
        return items.any { esMarca(d, it) }
    }

    // Prepara lo que dirá la voz si la frase es una pregunta: quita los signos de las
    // palabras interrogativas (el "?" se pone al final de la frase) y no dice el
    // pictograma de "interrogación" cuando va dentro de una frase.
    fun limpiar(context: Context, items: List<Pictograma>, formas: List<String>): List<String> {
        if (!esPregunta(context, items)) return formas

        val d = cargar(context)
        val resultado = formas.toMutableList()
        for ((i, pictograma) in items.withIndex()) {
            if (i >= resultado.size || !esMarca(d, pictograma)) continue
            resultado[i] = if (pictograma.imagen == "interrogacion" && items.size > 1) {
                ""
            } else {
                sinSignos(resultado[i])
            }
        }
        return resultado
    }
}