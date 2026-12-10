package com.example.talki

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File

class GrabacionGuiadaActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "TALKI"
        private const val MAXIMO_MS = 10_000   // una palabra o frase corta
    }

    // Claves internas de los grupos (los nombres que se ven se traducen)
    private val grupos = listOf(
        "Todos", "Favoritos", "Personas", "Acciones", "Comunicación", "Palabras",
        "Alimentos", "Emociones", "Salud", "Saludos", "Lugares", "Transporte",
        "Objetos", "Ropa", "Colegio", "Colores", "Otros"
    )

    // Pictogramas que se van a grabar, y por cuál vamos
    private var lista: List<Pictograma> = emptyList()
    private var posicion = 0
    private var guardadas = 0

    private var grabador: MediaRecorder? = null
    private var reproductor: MediaPlayer? = null
    private var grabando = false
    private var hayGrabacionNueva = false
    private lateinit var archivoTemporal: File

    private lateinit var zonaInicio: View
    private lateinit var zonaGrabacion: View
    private lateinit var spGrupo: Spinner
    private lateinit var chkSoloSinVoz: CheckBox
    private lateinit var chkPermiso: CheckBox
    private lateinit var txtProgreso: TextView
    private lateinit var imgGrande: ImageView
    private lateinit var txtPalabra: TextView
    private lateinit var txtEstado: TextView
    private lateinit var btnGrabar: Button
    private lateinit var btnEscuchar: Button
    private lateinit var btnGuardarSiguiente: Button
    private lateinit var btnAnterior: Button
    private lateinit var btnSaltar: Button

    // Pide el permiso del micrófono la primera vez que se pulsa "Grabar"
    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido: Boolean ->
            if (concedido) {
                empezarGrabacion()
            } else {
                aviso(getString(R.string.grabar_sin_permiso))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_grabacion_guiada)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        archivoTemporal = File(cacheDir, "voz_guiada_temporal.m4a")

        zonaInicio = findViewById(R.id.zonaInicio)
        zonaGrabacion = findViewById(R.id.zonaGrabacion)
        spGrupo = findViewById(R.id.spGrupo)
        chkSoloSinVoz = findViewById(R.id.chkSoloSinVoz)
        chkPermiso = findViewById(R.id.chkPermisoGuiada)
        txtProgreso = findViewById(R.id.txtProgreso)
        imgGrande = findViewById(R.id.imgGrande)
        txtPalabra = findViewById(R.id.txtPalabra)
        txtEstado = findViewById(R.id.txtEstadoGuiada)
        btnGrabar = findViewById(R.id.btnGrabarGuiada)
        btnEscuchar = findViewById(R.id.btnEscucharGuiada)
        btnGuardarSiguiente = findViewById(R.id.btnGuardarSiguiente)
        btnAnterior = findViewById(R.id.btnAnterior)
        btnSaltar = findViewById(R.id.btnSaltar)

        spGrupo.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            grupos.map { nombreGrupo(it) }
        )

        findViewById<Button>(R.id.btnVolverGuiada).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnEmpezar).setOnClickListener { empezar() }
        findViewById<Button>(R.id.btnTerminar).setOnClickListener { terminar() }

        btnGrabar.setOnClickListener {
            if (grabando) {
                pararGrabacion()
            } else {
                val permiso = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                if (permiso == PackageManager.PERMISSION_GRANTED) {
                    empezarGrabacion()
                } else {
                    pedirPermiso.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        btnEscuchar.setOnClickListener {
            // Si hay una grabación nueva se escucha esa; si no, la que ya estaba guardada
            val archivo = if (hayGrabacionNueva) {
                archivoTemporal
            } else {
                GrabacionesVoz.archivoSiExiste(this, actual().imagen)
            }
            if (archivo != null) reproducir(archivo)
        }

        btnGuardarSiguiente.setOnClickListener { guardarYSeguir() }
        btnSaltar.setOnClickListener { irSiguiente() }
        btnAnterior.setOnClickListener { irAnterior() }
    }

    private fun aviso(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    private fun actual(): Pictograma = lista[posicion]

    // Nombre visible de un grupo
    private fun nombreGrupo(clave: String): String =
        if (clave == "Todos") getString(R.string.guiada_grupo_todos) else Idioma.categoria(this, clave)

    // ---------- Preparación ----------

    private fun empezar() {
        if (!chkPermiso.isChecked) {
            aviso(getString(R.string.grabar_falta_permiso))
            return
        }

        val grupo = grupos[spGrupo.selectedItemPosition]
        val soloSinVoz = chkSoloSinVoz.isChecked

        val candidatos = PictogramaRepo.cargarTodos(this)
            .filter { !Ocultos.estaOculto(this, it.imagen) }
            .filter {
                when (grupo) {
                    "Todos" -> true
                    "Favoritos" -> Favoritos.esFavorito(this, it.imagen)
                    else -> it.categoria == grupo
                }
            }
            .filter { !soloSinVoz || !GrabacionesVoz.existe(this, it.imagen) }

        if (candidatos.isEmpty()) {
            aviso(getString(R.string.guiada_vacio))
            return
        }

        lista = candidatos
        posicion = 0
        guardadas = 0
        zonaInicio.visibility = View.GONE
        zonaGrabacion.visibility = View.VISIBLE
        mostrarActual()
    }

    // ---------- Pantalla de cada pictograma ----------

    private fun mostrarActual() {
        descartarGrabacionEnCurso()
        detenerReproduccion()
        hayGrabacionNueva = false

        val pictograma = actual()
        txtProgreso.text = getString(R.string.guiada_progreso, posicion + 1, lista.size)
        txtPalabra.text = pictograma.nombre
        Imagenes.poner(this, imgGrande, pictograma.imagen)
        actualizarBotones()
    }

    private fun actualizarBotones() {
        val pictograma = actual()
        val hayGuardada = GrabacionesVoz.existe(this, pictograma.imagen)

        btnGrabar.text = getString(if (grabando) R.string.grabar_parar else R.string.grabar_grabar)

        txtEstado.text = when {
            grabando -> getString(R.string.guiada_estado_grabando, pictograma.nombre)
            hayGrabacionNueva -> getString(R.string.guiada_estado_lista)
            hayGuardada -> getString(R.string.guiada_estado_tiene)
            else -> getString(R.string.guiada_estado_inicio, pictograma.nombre)
        }

        btnEscuchar.isEnabled = !grabando && (hayGrabacionNueva || hayGuardada)
        btnGuardarSiguiente.isEnabled = !grabando && hayGrabacionNueva
        btnAnterior.isEnabled = posicion > 0
        btnSaltar.text = getString(
            if (posicion < lista.size - 1) R.string.guiada_saltar else R.string.guiada_fin
        )
    }

    private fun guardarYSeguir() {
        if (!hayGrabacionNueva) return

        if (GrabacionesVoz.guardar(this, actual().imagen, archivoTemporal)) {
            guardadas++
            archivoTemporal.delete()
            hayGrabacionNueva = false
            irSiguiente()
        } else {
            aviso(getString(R.string.err_sin_espacio))
        }
    }

    private fun irSiguiente() {
        if (posicion < lista.size - 1) {
            posicion++
            mostrarActual()
        } else {
            terminar()
        }
    }

    private fun irAnterior() {
        if (posicion > 0) {
            posicion--
            mostrarActual()
        }
    }

    private fun terminar() {
        descartarGrabacionEnCurso()
        detenerReproduccion()

        val mensaje = when (guardadas) {
            0 -> getString(R.string.guiada_fin_0)
            1 -> getString(R.string.guiada_fin_1)
            else -> getString(R.string.guiada_fin_n, guardadas)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.guiada_fin_titulo)
            .setMessage(mensaje)
            .setCancelable(false)
            .setPositiveButton(R.string.cerrar) { _, _ -> finish() }
            .show()
    }

    // ---------- Grabar ----------

    private fun empezarGrabacion() {
        detenerReproduccion()
        try {
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64000)
            r.setAudioSamplingRate(44100)
            r.setMaxDuration(MAXIMO_MS)
            r.setOutputFile(archivoTemporal.absolutePath)
            // Al llegar al máximo, se para sola
            r.setOnInfoListener { _, que, _ ->
                if (que == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    pararGrabacion()
                }
            }
            r.prepare()
            r.start()

            grabador = r
            grabando = true
            hayGrabacionNueva = false
            actualizarBotones()
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido empezar a grabar", e)
            liberarGrabador()
            aviso(getString(R.string.grabar_err_empezar))
            actualizarBotones()
        }
    }

    private fun pararGrabacion() {
        val r = grabador ?: return
        try {
            r.stop()
            hayGrabacionNueva = archivoTemporal.exists() && archivoTemporal.length() > 0
        } catch (e: RuntimeException) {
            // Pasa si la grabación es demasiado corta
            hayGrabacionNueva = false
            archivoTemporal.delete()
            aviso(getString(R.string.grabar_err_corta))
        } finally {
            r.release()
            grabador = null
            grabando = false
            actualizarBotones()
        }
    }

    // Si se cambia de pictograma o se sale mientras se graba, se descarta lo grabado
    private fun descartarGrabacionEnCurso() {
        if (grabando) {
            try {
                grabador?.stop()
            } catch (e: Exception) {
                // grabación demasiado corta: se descarta
            }
        }
        liberarGrabador()
        if (::archivoTemporal.isInitialized) archivoTemporal.delete()
    }

    private fun liberarGrabador() {
        try {
            grabador?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error al liberar el grabador", e)
        }
        grabador = null
        grabando = false
    }

    // ---------- Escuchar ----------

    private fun reproducir(archivo: File) {
        detenerReproduccion()
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(archivo.absolutePath)
            mp.setOnCompletionListener {
                it.release()
                if (reproductor === it) reproductor = null
            }
            mp.prepare()
            reproductor = mp
            mp.start()
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido reproducir la grabación", e)
            aviso(getString(R.string.grabar_err_reproducir))
        }
    }

    private fun detenerReproduccion() {
        try {
            reproductor?.stop()
        } catch (e: Exception) {
            // ya estaba parado
        }
        reproductor?.release()
        reproductor = null
    }

    override fun onDestroy() {
        descartarGrabacionEnCurso()
        detenerReproduccion()
        super.onDestroy()
    }
}