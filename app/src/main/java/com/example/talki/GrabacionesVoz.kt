package com.example.talki

import android.content.Context
import android.util.Log
import java.io.File

// Guarda en el móvil las grabaciones de voz de los pictogramas, una por pictograma
// y por idioma, en la carpeta privada de la app.
object GrabacionesVoz {

    private const val TAG = "TALKI"
    private const val CARPETA = "voces"

    private fun carpeta(context: Context): File {
        val dir = File(Perfiles.carpeta(context), CARPETA)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // Las de español conservan el nombre de siempre; las de otros idiomas llevan el idioma.
    private fun nombreArchivo(imagen: String, idioma: String): String =
        if (idioma == "es") "$imagen.m4a" else "${imagen}_$idioma.m4a"

    // Archivo de la grabación en el idioma actual
    fun archivo(context: Context, imagen: String): File =
        File(carpeta(context), nombreArchivo(imagen, Idioma.codigo(context)))

    // Devuelve el archivo si hay grabación para ese pictograma en el idioma actual
    fun archivoSiExiste(context: Context, imagen: String): File? {
        val f = archivo(context, imagen)
        return if (f.exists() && f.length() > 0) f else null
    }

    fun existe(context: Context, imagen: String): Boolean = archivoSiExiste(context, imagen) != null

    // Copia la grabación temporal a su sitio definitivo
    fun guardar(context: Context, imagen: String, origen: File): Boolean {
        return try {
            origen.copyTo(archivo(context, imagen), overwrite = true)
            true
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido guardar la grabación", e)
            false
        }
    }

    // Borra la grabación del idioma actual
    fun eliminar(context: Context, imagen: String) {
        try {
            archivo(context, imagen).delete()
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido borrar la grabación", e)
        }
    }

    // Borra las grabaciones de todos los idiomas (al borrar un pictograma propio)
    fun eliminarTodas(context: Context, imagen: String) {
        for (idioma in Idioma.DISPONIBLES) {
            try {
                File(carpeta(context), nombreArchivo(imagen, idioma)).delete()
            } catch (e: Exception) {
                Log.e(TAG, "No se ha podido borrar una grabación", e)
            }
        }
    }
}