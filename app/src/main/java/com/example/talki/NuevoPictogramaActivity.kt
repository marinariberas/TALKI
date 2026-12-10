package com.example.talki

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class NuevoPictogramaActivity : AppCompatActivity() {

    private companion object {
        const val TAG = "TALKI"
        const val MAX_LETRAS = 30
    }

    private lateinit var imgVistaPrevia: ImageView
    private lateinit var etNombre: EditText
    private lateinit var spCategoria: Spinner
    private lateinit var txtAvisoFoto: TextView
    private lateinit var chkAutorizo: CheckBox

    // La imagen ya recortada, lista para guardar
    private var foto: Bitmap? = null

    // true si la imagen es una foto (hay que confirmar el permiso) y false si es un dibujo
    private var origenEsFoto = false

    // Claves internas de las categorías (siempre en español); lo que se ve se traduce
    private val categorias = listOf(
        "Personas", "Acciones", "Comunicación", "Palabras", "Alimentos", "Emociones",
        "Salud", "Saludos", "Lugares", "Transporte", "Objetos", "Ropa", "Colegio",
        "Colores", "Otros"
    )

    // Elegir una foto de la galería
    private val elegirDeGaleria =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val bitmap = cargarDesdeUri(uri)
                if (bitmap != null) {
                    ponerImagen(bitmap, true)
                } else {
                    aviso(getString(R.string.nuevo_err_abrir_foto))
                }
            }
        }

    // Hacer una foto con la cámara
    private val hacerFoto =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
            if (bitmap != null) ponerImagen(bitmap, true)
        }

    // Dibujar con el dedo: la otra pantalla deja el dibujo en un archivo temporal
    private val dibujar =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
            if (resultado.resultCode == Activity.RESULT_OK) {
                val archivo = File(cacheDir, DibujoActivity.ARCHIVO_RESULTADO)
                val bitmap = BitmapFactory.decodeFile(archivo.absolutePath)
                if (bitmap != null) {
                    ponerImagen(bitmap, false)
                } else {
                    aviso(getString(R.string.nuevo_err_abrir_dibujo))
                }
                archivo.delete()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nuevo_pictograma)
        Pantalla.ajustarBordes(this)

        imgVistaPrevia = findViewById(R.id.imgVistaPrevia)
        etNombre = findViewById(R.id.etNombre)
        spCategoria = findViewById(R.id.spCategoria)
        txtAvisoFoto = findViewById(R.id.txtAvisoFoto)
        chkAutorizo = findViewById(R.id.chkAutorizo)

        spCategoria.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            categorias.map { Idioma.categoria(this, it) }
        )

        findViewById<Button>(R.id.btnVolverNuevo).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnHacerFoto).setOnClickListener {
            try {
                hacerFoto.launch(null)
            } catch (e: Exception) {
                Log.e(TAG, "No se puede abrir la cámara", e)
                aviso(getString(R.string.nuevo_err_camara))
            }
        }

        findViewById<Button>(R.id.btnElegirGaleria).setOnClickListener {
            try {
                elegirDeGaleria.launch("image/*")
            } catch (e: Exception) {
                Log.e(TAG, "No se puede abrir la galería", e)
                aviso(getString(R.string.nuevo_err_galeria))
            }
        }

        findViewById<Button>(R.id.btnDibujar).setOnClickListener {
            try {
                dibujar.launch(Intent(this, DibujoActivity::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "No se puede abrir la pantalla de dibujo", e)
                aviso(getString(R.string.nuevo_err_pantalla_dibujo))
            }
        }

        findViewById<Button>(R.id.btnGuardarPictograma).setOnClickListener { guardar() }
    }

    private fun aviso(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    // Comprueba que todo está bien antes de guardar y avisa de lo que falte
    private fun guardar() {
        val nombre = etNombre.text.toString().trim()
        val clave = categorias[spCategoria.selectedItemPosition]
        val categoriaVisible = Idioma.categoria(this, clave)
        val imagen = foto

        when {
            imagen == null -> aviso(getString(R.string.nuevo_falta_imagen))
            nombre.isEmpty() -> aviso(getString(R.string.nuevo_falta_nombre))
            origenEsFoto && !chkAutorizo.isChecked ->
                aviso(getString(R.string.nuevo_falta_permiso))
            nombre.length > MAX_LETRAS ->
                aviso(getString(R.string.nuevo_nombre_largo, MAX_LETRAS))
            yaExiste(nombre, clave) ->
                aviso(getString(R.string.nuevo_ya_existe, nombre, categoriaVisible))
            else -> {
                if (PictogramasPropios.agregar(this, nombre, clave, imagen)) {
                    aviso(getString(R.string.nuevo_guardado, categoriaVisible))
                    finish()
                } else {
                    aviso(getString(R.string.err_sin_espacio))
                }
            }
        }
    }

    private fun yaExiste(nombre: String, categoria: String): Boolean {
        return PictogramaRepo.cargarTodos(this).any {
            it.categoria == categoria && it.nombre.equals(nombre, ignoreCase = true)
        }
    }

    // Recorta la imagen a un cuadrado, la reduce a 400x400 y la muestra.
    // El aviso y la casilla de permiso solo se enseñan si es una foto.
    private fun ponerImagen(original: Bitmap, esFoto: Boolean) {
        try {
            val lado = minOf(original.width, original.height)
            val x = (original.width - lado) / 2
            val y = (original.height - lado) / 2
            val recortada = Bitmap.createBitmap(original, x, y, lado, lado)
            val final = Bitmap.createScaledBitmap(recortada, 400, 400, true)

            foto = final
            origenEsFoto = esFoto
            imgVistaPrevia.setImageBitmap(final)

            val visibilidad = if (esFoto) View.VISIBLE else View.GONE
            txtAvisoFoto.visibility = visibilidad
            chkAutorizo.visibility = visibilidad
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido preparar la imagen", e)
            aviso(getString(R.string.nuevo_err_preparar))
        }
    }

    // Abre una foto de la galería, la reduce si es enorme y corrige su giro
    private fun cargarDesdeUri(uri: Uri): Bitmap? {
        return try {
            // 1) Leer solo el tamaño
            val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, medidas)
            }

            // 2) Reducir si la foto es muy grande, para no gastar memoria
            var muestra = 1
            while (medidas.outWidth / muestra > 1600 || medidas.outHeight / muestra > 1600) {
                muestra *= 2
            }
            val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opciones)
            } ?: return null

            // 3) Corregir el giro (las fotos del móvil suelen guardarse "de lado")
            val grados = try {
                contentResolver.openInputStream(uri)?.use { flujo ->
                    when (ExifInterface(flujo).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (e: Exception) {
                0f
            }

            if (grados == 0f) {
                bitmap
            } else {
                val matriz = Matrix().apply { postRotate(grados) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido abrir la foto", e)
            null
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Sin memoria al abrir la foto")
            null
        }
    }
}