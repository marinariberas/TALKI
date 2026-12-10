package com.example.talki

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File

class GrabarVozActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_IMAGEN = "imagen"
        const val EXTRA_NOMBRE = "nombre"
        private const val TAG = "TALKI"
        private const val MAXIMO_MS = 10_000   // una palabra o frase corta
    }

    private var imagen = ""
    private var nombre = ""

    private var grabador: MediaRecorder? = null
    private var reproductor: MediaPlayer? = null
    private var grabando = false
    private var hayGrabacionNueva = false
    private lateinit var archivoTemporal: File

    private lateinit var txtTitulo: TextView
    private lateinit var txtEstado: TextView
    private lateinit var txtGuardada: TextView
    private lateinit var btnGrabar: Button
    private lateinit var btnEscuchar: Button
    private lateinit var btnGuardar: Button
    private lateinit var btnBorrar: Button
    private lateinit var chkPermiso: CheckBox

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
        setContentView(R.layout.activity_grabar_voz)
        Pantalla.ajustarBordes(this, conTeclado = false)

        imagen = intent.getStringExtra(EXTRA_IMAGEN) ?: ""
        nombre = intent.getStringExtra(EXTRA_NOMBRE) ?: ""
        if (imagen.isEmpty()) {
            finish()
            return
        }
        archivoTemporal = File(cacheDir, "voz_temporal.m4a")

        txtTitulo = findViewById(R.id.txtTituloVoz)
        txtEstado = findViewById(R.id.txtEstadoVoz)
        txtGuardada = findViewById(R.id.txtGuardada)
        btnGrabar = findViewById(R.id.btnGrabar)
        btnEscuchar = findViewById(R.id.btnEscuchar)
        btnGuardar = findViewById(R.id.btnGuardarVoz)
        btnBorrar = findViewById(R.id.btnBorrarVoz)
        chkPermiso = findViewById(R.id.chkPermisoVoz)

        findViewById<Button>(R.id.btnVolverGrabar).setOnClickListener { finish() }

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
            val archivo = if (hayGrabacionNueva) archivoTemporal else GrabacionesVoz.archivoSiExiste(this, imagen)
            if (archivo != null) reproducir(archivo)
        }

        btnGuardar.setOnClickListener { guardar() }
        btnBorrar.setOnClickListener { confirmarBorrado() }

        actualizarPantalla()
    }

    private fun aviso(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    private fun actualizarPantalla() {
        val hayGuardada = GrabacionesVoz.existe(this, imagen)

        txtTitulo.text = getString(R.string.grabar_titulo, nombre)
        btnGrabar.text = getString(if (grabando) R.string.grabar_parar else R.string.grabar_grabar)

        txtEstado.text = getString(
            when {
                grabando -> R.string.grabar_estado_grabando
                hayGrabacionNueva -> R.string.grabar_estado_lista
                else -> R.string.grabar_estado_inicio
            }
        )
        txtGuardada.text = getString(
            if (hayGuardada) R.string.grabar_hay_guardada else R.string.grabar_no_guardada
        )

        btnEscuchar.isEnabled = !grabando && (hayGrabacionNueva || hayGuardada)
        btnGuardar.isEnabled = !grabando && hayGrabacionNueva
        btnBorrar.isEnabled = !grabando && hayGuardada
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
            actualizarPantalla()
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido empezar a grabar", e)
            liberarGrabador()
            aviso(getString(R.string.grabar_err_empezar))
            actualizarPantalla()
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
            actualizarPantalla()
        }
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

    // ---------- Guardar y borrar ----------

    private fun guardar() {
        if (!chkPermiso.isChecked) {
            aviso(getString(R.string.grabar_falta_permiso))
            return
        }
        if (GrabacionesVoz.guardar(this, imagen, archivoTemporal)) {
            archivoTemporal.delete()
            hayGrabacionNueva = false
            aviso(getString(R.string.grabar_guardada, nombre))
            actualizarPantalla()
        } else {
            aviso(getString(R.string.err_sin_espacio))
        }
    }

    private fun confirmarBorrado() {
        AlertDialog.Builder(this)
            .setTitle(R.string.grabar_borrar_titulo)
            .setMessage(getString(R.string.grabar_borrar_mensaje, nombre))
            .setPositiveButton(R.string.borrar) { _, _ ->
                detenerReproduccion()
                GrabacionesVoz.eliminar(this, imagen)
                aviso(getString(R.string.grabar_borrada))
                actualizarPantalla()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    override fun onDestroy() {
        if (grabando) {
            try {
                grabador?.stop()
            } catch (e: Exception) {
                // grabación demasiado corta: se descarta
            }
        }
        liberarGrabador()
        detenerReproduccion()
        if (::archivoTemporal.isInitialized) archivoTemporal.delete()
        super.onDestroy()
    }
}