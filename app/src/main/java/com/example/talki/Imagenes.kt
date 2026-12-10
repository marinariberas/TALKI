package com.example.talki

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import android.widget.ImageView

// Pone la imagen de un pictograma: si es uno propio, carga su foto;
// si no, busca el dibujo en la carpeta drawable de la app.
// Si algo falla, deja la imagen vacía en vez de cerrar la aplicación.
object Imagenes {

    private const val TAG = "TALKI"

    fun poner(context: Context, vista: ImageView, imagen: String) {
        try {
            if (PictogramasPropios.esPropio(imagen)) {
                val archivo = PictogramasPropios.archivoImagen(context, imagen)
                if (archivo.exists()) {
                    val bitmap = BitmapFactory.decodeFile(archivo.absolutePath)
                    if (bitmap != null) {
                        vista.setImageBitmap(bitmap)
                        return
                    }
                    Log.w(TAG, "No se ha podido leer la foto: $imagen")
                }
            }

            val id = context.resources.getIdentifier(imagen, "drawable", context.packageName)
            if (id != 0) {
                vista.setImageResource(id)
            } else {
                vista.setImageDrawable(null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al cargar la imagen $imagen", e)
            vista.setImageDrawable(null)
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Sin memoria al cargar la imagen $imagen")
            vista.setImageDrawable(null)
        }
    }
}