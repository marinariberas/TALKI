package com.example.talki

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

// Cantidades, plurales y artículos de los nombres de la frase:
//  - "Mucho", "Poco" o "Más" delante de un nombre concuerdan con él y lo ponen en plural.
//  - Si el cuidador lo activa, se añade el artículo (el, la / un, una) a un nombre que
//    va justo después de un verbo.
// Los datos de cada nombre están en assets/nombres.json.
object Sintagmas {

    private const val TAG = "TALKI"

    private class Nombre(
        val genero: String,            // "m" o "f"
        val plural: String?,           // plural en español (null si no hace falta)
        val incontable: Boolean,       // no se cuenta (agua, pan...)
        val etiquetaPlural: Boolean,   // el pictograma ya está en plural (Galletas...)
        val conEl: Boolean,            // femenino que lleva "el" (el agua)
        val enPlural: String?,
        val enIncontable: Boolean,
        val enEtiquetaPlural: Boolean,
        val enOmitir: Boolean          // en inglés no se toca (por ejemplo "Home")
    )

    private class Cantidad(
        val es: List<String>,          // masculino, femenino, masculino plural, femenino plural
        val enContable: String,
        val enIncontable: String
    )

    private class Datos(
        val nombres: Map<String, Nombre>,
        val cantidades: Map<String, Cantidad>,
        val verbosConObjeto: Set<String>
    )

    private var datos: Datos? = null

    private fun cargar(context: Context): Datos {
        datos?.let { return it }

        val nombres = mutableMapOf<String, Nombre>()
        val cantidades = mutableMapOf<String, Cantidad>()
        val verbos = mutableSetOf<String>()

        try {
            val json = context.assets.open("nombres.json").bufferedReader().use { it.readText() }
            val raiz = JSONObject(json)

            val jsonNombres = raiz.getJSONObject("nombres")
            for (clave in jsonNombres.keys()) {
                val n = jsonNombres.getJSONObject(clave)
                nombres[clave] = Nombre(
                    genero = n.optString("g", "m"),
                    plural = n.optString("pl").ifEmpty { null },
                    incontable = n.optBoolean("mass", false),
                    etiquetaPlural = n.optBoolean("plural", false),
                    conEl = n.optBoolean("el", false),
                    enPlural = n.optString("en_pl").ifEmpty { null },
                    enIncontable = n.optBoolean("en_mass", false),
                    enEtiquetaPlural = n.optBoolean("en_plural", false),
                    enOmitir = n.optBoolean("en_skip", false)
                )
            }

            val jsonCantidades = raiz.getJSONObject("cantidades")
            for (clave in jsonCantidades.keys()) {
                val c = jsonCantidades.getJSONObject(clave)
                val formas: JSONArray = c.getJSONArray("es")
                cantidades[clave] = Cantidad(
                    es = (0 until formas.length()).map { formas.getString(it) },
                    enContable = c.getString("en_contable"),
                    enIncontable = c.getString("en_incontable")
                )
            }

            val jsonVerbos = raiz.getJSONArray("verbos_con_objeto")
            for (i in 0 until jsonVerbos.length()) verbos.add(jsonVerbos.getString(i))
        } catch (e: Exception) {
            // Si el archivo falla, no se cambia nada y la app sigue funcionando
            Log.e(TAG, "No se ha podido leer nombres.json", e)
        }

        val nuevos = Datos(nombres, cantidades, verbos)
        datos = nuevos
        return nuevos
    }

    // Recibe lo que dirá la voz para cada pictograma y devuelve lo mismo con las
    // cantidades, los plurales y los artículos aplicados.
    fun ajustar(context: Context, items: List<Pictograma>, formas: List<String>): List<String> {
        val d = cargar(context)
        if (d.nombres.isEmpty() || formas.size != items.size) return formas

        val idioma = Idioma.codigo(context)
        val modo = AjustesVoz.articulos(context)   // 0 = ninguno, 1 = el/la, 2 = un/una
        val resultado = formas.toMutableList()

        var i = 0
        while (i < items.size) {
            val clave = items[i].imagen

            // 1) "Mucho", "Poco" o "Más" + nombre
            val cantidad = d.cantidades[clave]
            if (cantidad != null && i + 1 < items.size) {
                val nombre = d.nombres[items[i + 1].imagen]
                if (nombre != null && aplicarCantidad(cantidad, nombre, idioma, items, resultado, i)) {
                    i += 2
                    continue
                }
            }

            // 2) Artículo ante un nombre que va justo después de un verbo
            if (modo != 0 && i > 0 && items[i - 1].imagen in d.verbosConObjeto) {
                val nombre = d.nombres[clave]
                if (nombre != null && resultado[i].isNotBlank() &&
                    resultado[i].equals(items[i].nombre, ignoreCase = true)
                ) {
                    val articulo = articulo(nombre, resultado[i], idioma, modo)
                    if (articulo != null) resultado[i] = "$articulo ${resultado[i]}"
                }
            }
            i++
        }
        return resultado
    }

    // Cambia la cantidad y el nombre. Devuelve false si no se puede aplicar.
    private fun aplicarCantidad(
        c: Cantidad, n: Nombre, idioma: String,
        items: List<Pictograma>, resultado: MutableList<String>, i: Int
    ): Boolean {
        if (resultado[i].isBlank() || resultado[i + 1].isBlank()) return false
        // Si el nombre ya ha cambiado (por ejemplo "a casa"), no se toca
        if (!resultado[i + 1].equals(items[i + 1].nombre, ignoreCase = true)) return false

        if (idioma == "en") {
            if (n.enOmitir) return false
            resultado[i] = if (n.enIncontable) c.enIncontable else c.enContable
            if (!n.enIncontable && !n.enEtiquetaPlural && n.enPlural != null) {
                resultado[i + 1] = n.enPlural
            }
            return true
        }

        if (idioma != "es" || c.es.size < 4) return false
        val plural = !n.incontable
        val indice = (if (n.genero == "f") 1 else 0) + (if (plural) 2 else 0)
        resultado[i] = c.es[indice]
        if (plural && !n.etiquetaPlural && n.plural != null) {
            resultado[i + 1] = n.plural
        }
        return true
    }

    // El artículo que corresponde a un nombre, o null si no debe llevar
    private fun articulo(n: Nombre, texto: String, idioma: String, modo: Int): String? {
        return when (idioma) {
            "es" -> when (modo) {
                1 -> when {
                    n.etiquetaPlural -> if (n.genero == "f") "las" else "los"
                    n.genero == "f" && !n.conEl -> "la"
                    else -> "el"
                }
                2 -> when {
                    n.incontable -> null
                    n.etiquetaPlural -> if (n.genero == "f") "unas" else "unos"
                    else -> if (n.genero == "f") "una" else "un"
                }
                else -> null
            }
            "en" -> when {
                n.enOmitir -> null
                modo == 1 -> "the"
                modo == 2 -> when {
                    n.enIncontable || n.enEtiquetaPlural -> null
                    texto.first().lowercaseChar() in "aeiou" -> "an"
                    else -> "a"
                }
                else -> null
            }
            else -> null
        }
    }
}