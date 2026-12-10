package com.example.talki

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

object PictogramaRepo {

    private const val TAG = "TALKI"

    // Traducciones de los nombres en el idioma actual: la clave es el nombre de la imagen.
    // En español no hace falta: los nombres ya vienen en pictogramas.json.
    fun nombres(context: Context): Map<String, String> {
        val idioma = Idioma.codigo(context)
        if (idioma == "es") return emptyMap()

        val mapa = mutableMapOf<String, String>()
        try {
            val json = leerAssetComoTexto(context, "nombres_$idioma.json")
            val obj = JSONObject(json)
            for (clave in obj.keys()) {
                mapa[clave] = obj.getString(clave)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se han podido leer las traducciones ($idioma)", e)
        }
        return mapa
    }

    // Carga los pictogramas de la app y los propios. Si algo falla, devuelve
    // lo que se haya podido leer en vez de cerrar la aplicación.
    fun cargarTodos(context: Context): List<Pictograma> {
        val lista = mutableListOf<Pictograma>()
        val traducciones = nombres(context)

        try {
            val json = leerAssetComoTexto(context, "pictogramas.json")
            val array = JSONArray(json)

            for (i in 0 until array.length()) {
                try {
                    val obj = array.getJSONObject(i)
                    val imagen = obj.getString("imagen")
                    lista.add(
                        Pictograma(
                            id = obj.getInt("id"),
                            // El nombre en el idioma actual o, si no hay, el de español
                            nombre = traducciones[imagen] ?: obj.getString("nombre"),
                            categoria = obj.getString("categoria"),
                            imagen = imagen
                        )
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Pictograma número $i del JSON no válido: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido leer pictogramas.json", e)
        }

        // Añade los pictogramas propios creados por el cuidador
        lista.addAll(PictogramasPropios.listar(context))
        return lista
    }

    private fun leerAssetComoTexto(context: Context, nombreArchivo: String): String {
        return context.assets.open(nombreArchivo).bufferedReader().use { it.readText() }
    }
}