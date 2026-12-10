package com.example.talki

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

// Una frase guardada: una lista de pictogramas
data class FraseGuardada(val id: Long, val items: List<Pictograma>) {
    val texto: String get() = items.joinToString(" ") { it.nombre }

    // Las frases que vienen con la app tienen id negativo y no se pueden borrar
    val esBase: Boolean get() = id < 0
}

enum class ResultadoGuardado { GUARDADA, REPETIDA, LLENA, ERROR }

// Guarda en el móvil las frases que el usuario usa a menudo.
object FrasesGuardadas {

    private const val TAG = "TALKI"
    private const val ARCHIVO = "frases.json"
    private const val ARCHIVO_BASE = "frases_base.json"
    const val MAXIMO = 30

    private fun archivo(context: Context) = File(Perfiles.carpeta(context), ARCHIVO)

    // Frases que vienen con la app (assets/frases_base.json): salen siempre, en todos
    // los perfiles, y no se pueden borrar. Si a una le falta algún pictograma, se salta.
    private fun listarBase(context: Context): List<FraseGuardada> {
        val texto = try {
            context.assets.open(ARCHIVO_BASE).bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            return emptyList()
        }

        val actuales = PictogramaRepo.cargarTodos(context).associateBy { it.imagen }
        val lista = mutableListOf<FraseGuardada>()
        try {
            val array = JSONArray(texto)
            for (i in 0 until array.length()) {
                try {
                    val obj = array.getJSONObject(i)
                    val imagenes = obj.getJSONArray("imagenes")
                    val items = mutableListOf<Pictograma>()
                    for (j in 0 until imagenes.length()) {
                        val clave = imagenes.getString(j)
                        val pictograma = actuales[clave]
                        if (pictograma == null) {
                            Log.w(TAG, "Frase base ${obj.optLong("id")}: falta el pictograma '$clave'")
                            items.clear()
                            break
                        }
                        items.add(pictograma)
                    }
                    if (items.isNotEmpty()) lista.add(FraseGuardada(-obj.getLong("id"), items))
                } catch (e: Exception) {
                    Log.w(TAG, "Frase base número $i no válida: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido leer frases_base.json", e)
        }
        return lista
    }

    // Todas las frases: primero las que vienen con la app y después las del perfil
    fun listar(context: Context): List<FraseGuardada> = listarBase(context) + listarPropias(context)

    // Solo las frases que ha guardado este perfil
    private fun listarPropias(context: Context): List<FraseGuardada> {
        val fichero = archivo(context)
        if (!fichero.exists()) return emptyList()

        // Pictogramas con su nombre en el idioma actual: así las frases guardadas
        // se ven en el idioma que esté elegido, aunque se guardaran en otro.
        val actuales = PictogramaRepo.cargarTodos(context).associateBy { it.imagen }

        val lista = mutableListOf<FraseGuardada>()
        try {
            val array = JSONArray(fichero.readText())
            for (i in 0 until array.length()) {
                try {
                    val obj = array.getJSONObject(i)
                    val itemsJson = obj.getJSONArray("items")
                    val items = mutableListOf<Pictograma>()
                    for (j in 0 until itemsJson.length()) {
                        val p = itemsJson.getJSONObject(j)
                        val imagen = p.getString("imagen")
                        val guardado = Pictograma(
                            id = p.getInt("id"),
                            nombre = p.getString("nombre"),
                            categoria = p.getString("categoria"),
                            imagen = imagen
                        )
                        items.add(actuales[imagen] ?: guardado)
                    }
                    if (items.isNotEmpty()) lista.add(FraseGuardada(obj.getLong("id"), items))
                } catch (e: Exception) {
                    Log.w(TAG, "Frase guardada número $i no válida: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido leer la lista de frases guardadas", e)
        }
        return lista
    }

    // Se escribe primero en un archivo temporal y luego se cambia por el definitivo,
    // para que un fallo a mitad no deje la lista rota.
    private fun guardarLista(context: Context, lista: List<FraseGuardada>) {
        val array = JSONArray()
        for (frase in lista) {
            val obj = JSONObject()
            obj.put("id", frase.id)
            val itemsJson = JSONArray()
            for (p in frase.items) {
                val po = JSONObject()
                po.put("id", p.id)
                po.put("nombre", p.nombre)
                po.put("categoria", p.categoria)
                po.put("imagen", p.imagen)
                itemsJson.put(po)
            }
            obj.put("items", itemsJson)
            array.put(obj)
        }

        val destino = archivo(context)
        val temporal = File(Perfiles.carpeta(context), "$ARCHIVO.tmp")
        temporal.writeText(array.toString())
        if (!temporal.renameTo(destino)) {
            destino.writeText(array.toString())
            temporal.delete()
        }
    }

    fun agregar(context: Context, items: List<Pictograma>): ResultadoGuardado {
        return try {
            val propias = listarPropias(context)
            val texto = items.joinToString(" ") { it.nombre }

            // Repetida: ni entre las del perfil ni entre las que vienen con la app
            val todas = listarBase(context) + propias
            if (todas.any { it.texto.equals(texto, ignoreCase = true) }) {
                return ResultadoGuardado.REPETIDA
            }
            if (propias.size >= MAXIMO) return ResultadoGuardado.LLENA

            guardarLista(context, propias + FraseGuardada(System.currentTimeMillis(), items))
            ResultadoGuardado.GUARDADA
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido guardar la frase", e)
            ResultadoGuardado.ERROR
        }
    }

    fun eliminar(context: Context, id: Long) {
        if (id < 0) return   // las frases que vienen con la app no se borran
        try {
            guardarLista(context, listarPropias(context).filter { it.id != id })
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido borrar la frase", e)
        }
    }
}