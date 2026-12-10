package com.example.talki

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

// Guarda los pictogramas creados por el cuidador: la foto, en la carpeta privada
// de la app, y sus datos (nombre y categoría) en un archivo JSON.
object PictogramasPropios {

    private const val TAG = "TALKI"
    private const val CARPETA = "propios"
    private const val ARCHIVO_DATOS = "propios.json"
    const val PREFIJO = "propio_"

    // Los pictogramas propios se reconocen porque su "imagen" empieza por "propio_"
    fun esPropio(imagen: String): Boolean = imagen.startsWith(PREFIJO)

    fun archivoImagen(context: Context, imagen: String): File {
        val carpeta = File(Perfiles.carpeta(context), CARPETA)
        if (!carpeta.exists()) carpeta.mkdirs()
        return File(carpeta, "$imagen.jpg")
    }

    private fun archivoDatos(context: Context) = File(Perfiles.carpeta(context), ARCHIVO_DATOS)

    // Devuelve los pictogramas propios. Se ignoran los que estén mal guardados
    // o a los que les falte la foto.
    fun listar(context: Context): List<Pictograma> {
        val archivo = archivoDatos(context)
        if (!archivo.exists()) return emptyList()

        val lista = mutableListOf<Pictograma>()
        try {
            val array = JSONArray(archivo.readText())
            for (i in 0 until array.length()) {
                try {
                    val obj = array.getJSONObject(i)
                    val imagen = obj.getString("imagen")
                    if (!archivoImagen(context, imagen).exists()) {
                        Log.w(TAG, "Falta la foto de un pictograma propio: $imagen")
                        continue
                    }
                    lista.add(
                        Pictograma(
                            id = obj.getInt("id"),
                            nombre = obj.getString("nombre"),
                            categoria = obj.getString("categoria"),
                            imagen = imagen
                        )
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Pictograma propio número $i no válido: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido leer la lista de pictogramas propios", e)
        }
        return lista
    }

    // Se escribe primero en un archivo temporal y luego se cambia por el definitivo,
    // para que un fallo a mitad no deje la lista rota.
    private fun guardarLista(context: Context, lista: List<Pictograma>) {
        val array = JSONArray()
        for (p in lista) {
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("nombre", p.nombre)
            obj.put("categoria", p.categoria)
            obj.put("imagen", p.imagen)
            array.put(obj)
        }

        val destino = archivoDatos(context)
        val temporal = File(Perfiles.carpeta(context), "$ARCHIVO_DATOS.tmp")
        temporal.writeText(array.toString())
        if (!temporal.renameTo(destino)) {
            destino.writeText(array.toString())
            temporal.delete()
        }
    }

    // Devuelve true si se ha guardado bien y false si ha fallado (por ejemplo, sin espacio)
    fun agregar(context: Context, nombre: String, categoria: String, foto: Bitmap): Boolean {
        val marca = System.currentTimeMillis()
        val imagen = "$PREFIJO$marca"
        val archivo = archivoImagen(context, imagen)

        return try {
            FileOutputStream(archivo).use { salida ->
                foto.compress(Bitmap.CompressFormat.JPEG, 90, salida)
            }
            val lista = listar(context).toMutableList()
            lista.add(Pictograma((marca % 1_000_000_000L).toInt(), nombre, categoria, imagen))
            guardarLista(context, lista)
            true
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido guardar el pictograma propio", e)
            archivo.delete() // no dejar una foto suelta sin su entrada
            false
        }
    }

    fun eliminar(context: Context, imagen: String) {
        try {
            archivoImagen(context, imagen).delete()
            guardarLista(context, listar(context).filter { it.imagen != imagen })
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido borrar el pictograma propio", e)
        }
    }
}