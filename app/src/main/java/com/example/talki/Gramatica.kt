package com.example.talki

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

// Mejora la gramática de la frase que dice la voz: conjuga los verbos según el sujeto,
// cambia el tiempo (pasado, presente o futuro) según las marcas de la frase
// ("Ayer", "Mañana", "Luego", "Terminado"...) y añade las preposiciones:
//  - tras ir, caminar y correr: "voy al parque"
//  - tras estar: "estoy en casa"
//  - tras otros verbos, un lugar: "duermo en la cama"
//  - una persona tras un verbo: "juego con mamá", "abrazo a mamá"
//  - un instrumento: "pinto con lápiz"
//  - posesión: "libro de mamá"
// Son reglas sencillas, no inteligencia artificial: tablas en assets/gramatica.json
// y assets/preposiciones.json.
object Gramatica {

    private const val TAG = "TALKI"

    private enum class Tiempo { PASADO, PRESENTE, FUTURO }

    // Todas las listas de formas tienen 6 elementos, por personas:
    // 0 = yo, 1 = tú, 2 = él/ella, 3 = nosotros, 4 = vosotros, 5 = ellos
    private class Verbo(
        val presente: Map<String, List<String>>,   // idioma -> formas
        val pasado: Map<String, List<String>>,
        val futuro: Map<String, List<String>>,     // solo si no se puede calcular
        val infinitivo: String?,                   // para el futuro español con "ir a"
        val reflexivo: Boolean,
        val complemento: String
    )

    private class Marcas(val claves: Set<String>, val nombres: Set<String>)

    private class Datos(
        val sujetos: Map<String, Int>,
        val verbos: Map<String, Verbo>,
        val movimiento: Set<String>,
        val complementos: Map<String, Map<String, String>>,
        val ubicacion: Set<String>,
        val complementosUbicacion: Map<String, Map<String, String>>,
        val marcas: Map<Tiempo, Marcas>,
        val personas: Map<String, Map<String, String>>,
        val prepPersona: Map<String, Map<String, String>>,
        val verbosLugar: Set<String>,
        val instrumentos: Set<String>,
        val prepInstrumento: Map<String, Map<String, String>>,
        val categoriasPosesion: Set<String>
    )

    private var datos: Datos? = null

    // ---------- Lectura de los archivos de datos ----------

    // Una lista de 6 formas; si en el archivo hay un solo texto, vale para las 6 personas
    private fun formasDe(obj: JSONObject, clave: String): List<String>? {
        val valor = obj.opt(clave) ?: return null
        return when (valor) {
            is JSONArray -> if (valor.length() == 6) (0 until 6).map { valor.getString(it) } else null
            is String -> List(6) { valor }
            else -> null
        }
    }

    private fun conjuntoDe(array: JSONArray?): Set<String> {
        if (array == null) return emptySet()
        return (0 until array.length()).map { array.getString(it) }.toSet()
    }

    // Una tabla "clave" -> { idioma: texto }, como tras_movimiento o prep_persona
    private fun tablaDe(obj: JSONObject?): Map<String, Map<String, String>> {
        if (obj == null) return emptyMap()
        val tabla = mutableMapOf<String, Map<String, String>>()
        for (clave in obj.keys()) {
            val porIdioma = mutableMapOf<String, String>()
            val fila = obj.getJSONObject(clave)
            for (idioma in fila.keys()) porIdioma[idioma] = fila.getString(idioma)
            tabla[clave] = porIdioma
        }
        return tabla
    }

    private fun cargar(context: Context): Datos {
        datos?.let { return it }

        val sujetos = mutableMapOf<String, Int>()
        val verbos = mutableMapOf<String, Verbo>()
        var movimiento: Set<String> = emptySet()
        var complementos: Map<String, Map<String, String>> = emptyMap()
        var ubicacion: Set<String> = emptySet()
        var complementosUbicacion: Map<String, Map<String, String>> = emptyMap()
        val marcas = mutableMapOf<Tiempo, Marcas>()

        var personas: Map<String, Map<String, String>> = emptyMap()
        var prepPersona: Map<String, Map<String, String>> = emptyMap()
        var verbosLugar: Set<String> = emptySet()
        var instrumentos: Set<String> = emptySet()
        var prepInstrumento: Map<String, Map<String, String>> = emptyMap()
        var categoriasPosesion: Set<String> = emptySet()

        try {
            val json = context.assets.open("gramatica.json").bufferedReader().use { it.readText() }
            val raiz = JSONObject(json)

            val jsonSujetos = raiz.getJSONObject("sujetos")
            for (clave in jsonSujetos.keys()) {
                sujetos[clave] = jsonSujetos.getInt(clave)
            }

            val jsonVerbos = raiz.getJSONObject("verbos")
            for (clave in jsonVerbos.keys()) {
                val v = jsonVerbos.getJSONObject(clave)
                val presente = mutableMapOf<String, List<String>>()
                val pasado = mutableMapOf<String, List<String>>()
                val futuro = mutableMapOf<String, List<String>>()
                for (idioma in Idioma.DISPONIBLES) {
                    formasDe(v, idioma)?.let { presente[idioma] = it }
                    formasDe(v, "${idioma}_pas")?.let { pasado[idioma] = it }
                    formasDe(v, "${idioma}_fut")?.let { futuro[idioma] = it }
                }
                verbos[clave] = Verbo(
                    presente, pasado, futuro,
                    v.optString("inf").ifEmpty { null },
                    v.optBoolean("refl", false),
                    v.optString("compl", "")
                )
            }

            // Verbos de movimiento y lo que se dice tras ellos ("a casa", "en autobús")
            movimiento = conjuntoDe(raiz.optJSONArray("movimiento"))
            complementos = tablaDe(raiz.optJSONObject("tras_movimiento"))

            // Verbos de ubicación (estar) y lo que se dice tras ellos ("en casa")
            ubicacion = conjuntoDe(raiz.optJSONArray("ubicacion"))
            complementosUbicacion = tablaDe(raiz.optJSONObject("tras_ubicacion"))

            // Palabras que marcan el tiempo de la frase
            val jsonTiempos = raiz.optJSONObject("tiempos")
            if (jsonTiempos != null) {
                val nombres = mapOf(
                    "pasado" to Tiempo.PASADO,
                    "presente" to Tiempo.PRESENTE,
                    "futuro" to Tiempo.FUTURO
                )
                for ((nombre, tiempo) in nombres) {
                    val obj = jsonTiempos.optJSONObject(nombre) ?: continue
                    marcas[tiempo] = Marcas(
                        conjuntoDe(obj.optJSONArray("claves")),
                        conjuntoDe(obj.optJSONArray("nombres"))
                    )
                }
            }
        } catch (e: Exception) {
            // Si el archivo falla, no se cambia nada y la app sigue funcionando
            Log.e(TAG, "No se ha podido leer gramatica.json", e)
        }

        // Preposiciones: personas, instrumentos y lugares tras otros verbos.
        // Es un archivo aparte: si falla, solo se pierden estas preposiciones.
        try {
            val json = context.assets.open("preposiciones.json").bufferedReader().use { it.readText() }
            val raiz = JSONObject(json)
            personas = tablaDe(raiz.optJSONObject("personas"))
            prepPersona = tablaDe(raiz.optJSONObject("prep_persona"))
            verbosLugar = conjuntoDe(raiz.optJSONArray("verbos_lugar"))
            instrumentos = conjuntoDe(raiz.optJSONArray("instrumentos"))
            prepInstrumento = tablaDe(raiz.optJSONObject("prep_instrumento"))
            categoriasPosesion = conjuntoDe(raiz.optJSONArray("posesion_categorias"))
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido leer preposiciones.json", e)
        }

        val nuevos = Datos(
            sujetos, verbos, movimiento, complementos, ubicacion, complementosUbicacion, marcas,
            personas, prepPersona, verbosLugar, instrumentos, prepInstrumento, categoriasPosesion
        )
        datos = nuevos
        return nuevos
    }

    // ---------- Utilidades ----------

    // Sin tildes ni mayúsculas: "Mañana" -> "manana"
    private fun normalizar(texto: String): String {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()
            .trim()
    }

    // ¿Este pictograma marca un tiempo? Se reconoce por su imagen o por su nombre
    // (así también valen los pictogramas propios llamados "Ayer" o "Mañana").
    private fun tiempoDe(d: Datos, pictograma: Pictograma): Tiempo? {
        val nombre = normalizar(pictograma.nombre)
        for ((tiempo, marca) in d.marcas) {
            if (pictograma.imagen in marca.claves || nombre in marca.nombres) return tiempo
        }
        return null
    }

    // Une una preposición y un nombre: "con" + "mamá", "a" + "el amigo" -> "al amigo"
    private fun unir(preposicion: String, nombre: String, idioma: String): String {
        if (preposicion.isEmpty()) return nombre
        if (idioma == "e        val resultado = items.map { it.nombre }.toMutableList()\n" +
            "        if (!AjustesVoz.conjugar(context)) return resultados" && nombre.startsWith("el ")) {
            if (preposicion == "a") return "al " + nombre.substring(3)
            if (preposicion == "de") return "del " + nombre.substring(3)
        }
        return "$preposicion $nombre"
    }
    // Los números que se pueden juntar y el dígito que aporta cada uno
    private val DIGITOS = mapOf(
        "cero" to "0", "uno" to "1", "dos" to "2", "tres" to "3", "cuatro" to "4",
        "cinco" to "5", "seis" to "6", "siete" to "7", "ocho" to "8", "nueve" to "9",
        "diez" to "10"
    )

    // Varios números seguidos forman uno solo: "Uno" + "Tres" -> "13".
    // El primero dice el número entero y los demás se callan (texto vacío).
    private fun unirNumeros(items: List<Pictograma>, resultado: MutableList<String>) {
        var i = 0
        while (i < items.size) {
            if (DIGITOS.containsKey(items[i].imagen)) {
                var fin = i
                while (fin + 1 < items.size && DIGITOS.containsKey(items[fin + 1].imagen)) {
                    fin++
                }
                if (fin > i) {
                    val numero = (i..fin).joinToString("") { DIGITOS.getValue(items[it].imagen) }
                    resultado[i] = numero
                    for (j in i + 1..fin) resultado[j] = ""
                }
                i = fin + 1
            } else {
                i++
            }
        }
    }

    // Futuro en español: "voy a" + infinitivo ("voy a comer", "voy a vestirme")
    private fun futuroConIr(d: Datos, verbo: Verbo, persona: Int, idioma: String): String? {
        if (idioma != "es") return null
        val infinitivo = verbo.infinitivo ?: return null
        val ir = d.verbos["ir"]?.presente?.get(idioma) ?: return null
        val pronombres = listOf("me", "te", "se", "nos", "os", "se")
        val sufijo = if (verbo.reflexivo) pronombres[persona] else ""
        return "${ir[persona]} a $infinitivo$sufijo${verbo.complemento}"
    }

    // La forma del verbo para una persona y un tiempo. Devuelve null si no hay formas.
    private fun conjugar(
        d: Datos, clave: String, verbo: Verbo, persona: Int,
        idioma: String, tiempo: Tiempo, negado: Boolean
    ): String? {
        val presente = verbo.presente[idioma] ?: return null
        val pasado = verbo.pasado[idioma] ?: presente

        if (idioma == "en") {
            // Forma "plana" del verbo para esa persona (la 3ª del singular usa la del plural)
            val base = if (persona == 2) presente[5] else presente[persona]

            // En inglés, "No" + verbo se dice con "do not", "did not" o "will not"
            if (negado && clave != "noquerer") {
                if (clave == "ser") {
                    return when (tiempo) {
                        Tiempo.PRESENTE ->
                            listOf("am not", "are not", "is not", "are not", "are not", "are not")[persona]
                        Tiempo.PASADO -> if (persona == 0 || persona == 2) "was not" else "were not"
                        Tiempo.FUTURO -> "will not be"
                    }
                }
                return when (tiempo) {
                    Tiempo.PRESENTE -> (if (persona == 2) "does not " else "do not ") + base
                    Tiempo.PASADO -> "did not $base"
                    Tiempo.FUTURO -> "will not $base"
                }
            }

            return when (tiempo) {
                Tiempo.PRESENTE -> presente[persona]
                Tiempo.PASADO -> pasado[persona]
                Tiempo.FUTURO -> verbo.futuro[idioma]?.get(persona)
                    ?: if (clave == "ser") "will be" else "will $base"
            }
        }

        return when (tiempo) {
            Tiempo.PRESENTE -> presente[persona]
            Tiempo.PASADO -> pasado[persona]
            Tiempo.FUTURO -> verbo.futuro[idioma]?.get(persona)
                ?: futuroConIr(d, verbo, persona, idioma)
                ?: presente[persona]
        }
    }

    // ---------- Lo que usa la barra de frase ----------

    // Devuelve lo que debe decir la voz para cada pictograma de la frase.
    // Si no hay nada que mejorar (o está desactivado), son los nombres tal cual.
    // Un texto vacío significa "no decir nada" (la palabra ya está dentro de otra).
    fun formas(context: Context, items: List<Pictograma>): List<String> {
        val resultado = items.map { it.nombre }.toMutableList()
        unirNumeros(items, resultado)
        if (!AjustesVoz.conjugar(context)) return resultado

        val idioma = Idioma.codigo(context)
        val d = cargar(context)

        // 1) Tiempo de la frase: el de la última marca ("Ayer", "Mañana", "Luego"...)
        var tiempo = Tiempo.PRESENTE
        var hayVerboAntes = false
        val terminados = mutableListOf<Int>()
        for ((i, pictograma) in items.withIndex()) {
            val marca = tiempoDe(d, pictograma)
            if (marca != null) {
                if (pictograma.imagen == "terminar") {
                    // "Terminado" solo indica pasado detrás de un verbo (no detrás de "querer")
                    if (hayVerboAntes) {
                        tiempo = marca
                        terminados.add(i)
                    }
                } else {
                    tiempo = marca
                }
            }
            if (d.verbos.containsKey(pictograma.imagen) &&
                pictograma.imagen != "querer" && pictograma.imagen != "noquerer"
            ) {
                hayVerboAntes = true
            }
        }

        // 2) Sujetos, verbos, "No", complementos y preposiciones
        var persona: Int? = null        // sujeto vigente
        var yaConjugado = false         // el primer verbo tras el sujeto ya se ha conjugado
        var algunConjugado = false      // se ha conjugado algún verbo en la frase
        var posicionNo = -1             // posición de un "No" que espera su verbo
        var trasMovimiento = false      // el pictograma anterior era ir/caminar/correr o su complemento
        var trasUbicacion = false       // el pictograma anterior era estar o su complemento
        var trasVerboLugar = false      // el pictograma anterior era un verbo que admite "en" + lugar
        var trasQuerer = false          // el verbo anterior era "querer" (en inglés lleva "to")
        var verboActivo: String? = null // último verbo de la oración actual

        for ((i, pictograma) in items.withIndex()) {
            val clave = pictograma.imagen

            // Tras ir, caminar o correr: "a casa", "al parque", "en autobús"...
            // Se pueden encadenar ("a casa en autobús").
            if (trasMovimiento) {
                val complemento = d.complementos[clave]?.get(idioma)
                if (complemento != null) {
                    resultado[i] = complemento
                    continue
                }
            }

            // Tras estar: "en casa", "en el colegio", "en la cama"...
            if (trasUbicacion) {
                val complemento = d.complementosUbicacion[clave]?.get(idioma)
                if (complemento != null) {
                    resultado[i] = complemento
                    continue
                }
            }

            // Tras dormir, comer, jugar...: "en la cama", "en el parque"...
            if (trasVerboLugar) {
                val complemento = d.complementosUbicacion[clave]?.get(idioma)
                if (complemento != null) {
                    resultado[i] = complemento
                    continue
                }
            }

            val eraQuerer = trasQuerer
            trasQuerer = false
            trasMovimiento = clave in d.movimiento
            trasUbicacion = clave in d.ubicacion
            trasVerboLugar = false

            // Una persona tras un verbo: "con mamá", "a mamá". Si justo después viene
            // otro verbo, esa persona es un sujeto nuevo ("Mamá come, Papá bebe").
            val nombrePersona = d.personas[clave]?.get(idioma)
            if (nombrePersona != null) {
                val siguienteEsVerbo =
                    i + 1 < items.size && d.verbos.containsKey(items[i + 1].imagen)
                if (!siguienteEsVerbo) {
                    val verboAnterior = verboActivo
                    if (verboAnterior != null && d.prepPersona.containsKey(verboAnterior)) {
                        val preposicion = d.prepPersona[verboAnterior]?.get(idioma) ?: ""
                        resultado[i] = unir(preposicion, nombrePersona, idioma)
                        continue
                    }
                    // Sin verbo: "Libro Mamá" -> "libro de mamá"
                    if (verboAnterior == null && idioma == "es" && i > 0 &&
                        items[i - 1].categoria in d.categoriasPosesion
                    ) {
                        resultado[i] = unir("de", nombrePersona, idioma)
                        continue
                    }
                }
            }

            // Un instrumento tras ciertos verbos: "pinto con lápiz"
            val verboAnteriorInstr = verboActivo
            if (verboAnteriorInstr != null && clave in d.instrumentos) {
                val preposicion = d.prepInstrumento[verboAnteriorInstr]?.get(idioma)
                if (preposicion != null) {
                    resultado[i] = "$preposicion ${pictograma.nombre}"
                    continue
                }
            }

            // Un sujeto nuevo empieza una oración nueva
            val sujeto = d.sujetos[clave]
            if (sujeto != null) {
                persona = sujeto
                yaConjugado = false
                posicionNo = -1
                verboActivo = null
                continue
            }

            // "No" no cambia el sujeto: espera al verbo
            if (clave == "no") {
                posicionNo = i
                continue
            }

            // Recordamos el último verbo de la oración, aunque no se conjugue
            if (d.verbos.containsKey(clave)) {
                verboActivo = clave
                trasVerboLugar = clave in d.verbosLugar
            }

            val verbo = d.verbos[clave] ?: continue
            if (verbo.presente[idioma] == null) continue   // verbo sin formas en este idioma

            if (persona != null && !yaConjugado) {
                // Solo se conjuga el primer verbo después de un sujeto
                val negado = idioma == "en" && posicionNo >= 0
                val forma = conjugar(d, clave, verbo, persona, idioma, tiempo, negado) ?: continue

                if (negado && clave != "noquerer") resultado[posicionNo] = ""
                resultado[i] = forma
                yaConjugado = true
                algunConjugado = true
                posicionNo = -1
                if (clave == "querer" || clave == "noquerer") trasQuerer = true
            } else if (idioma == "en" && eraQuerer) {
                // "I wanted to eat": el verbo que sigue a "want" lleva "to"
                resultado[i] = "to ${pictograma.nombre}"
            }
        }

        // 3) "Terminado" ya está dicho en el pasado del verbo: no se repite
        if (tiempo == Tiempo.PASADO && algunConjugado) {
            for (i in terminados) resultado[i] = ""
        }
        return Sintagmas.ajustar(context, items, resultado)
    }
}