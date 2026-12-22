package com.example.talki

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

// Menú del Modo cuidador, organizado por secciones.
class CuidadorActivity : AppCompatActivity() {

    private lateinit var btnPerfiles: Button
    private lateinit var btnBloqueo: Button

    // Selector de Android para elegir dónde guardar la copia de seguridad
    private val crearCopia = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> if (uri != null) exportarCopia(uri) }

    // Selector de Android para elegir la copia que se quiere restaurar
    private val abrirCopia = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) preguntarModoCopia(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cuidador)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        findViewById<Button>(R.id.btnVolverCuidador).setOnClickListener { finish() }

        // ----- Perfiles -----
        btnPerfiles = findViewById(R.id.btnPerfiles)
        btnPerfiles.setOnClickListener {
            startActivity(Intent(this, PerfilesActivity::class.java))
        }
        findViewById<Button>(R.id.btnEstadisticas).setOnClickListener {
            startActivity(Intent(this, EstadisticasActivity::class.java))
        }

        // ----- Pictogramas -----
        findViewById<Button>(R.id.btnGestionar).setOnClickListener {
            startActivity(Intent(this, GestionPictogramasActivity::class.java))
        }
        findViewById<Button>(R.id.btnNuevoPictograma).setOnClickListener {
            startActivity(Intent(this, NuevoPictogramaActivity::class.java))
        }

        // ----- Voz -----
        findViewById<Button>(R.id.btnGrabacionGuiada).setOnClickListener {
            startActivity(Intent(this, GrabacionGuiadaActivity::class.java))
        }
        findViewById<Button>(R.id.btnAjustesVoz).setOnClickListener {
            startActivity(Intent(this, AjustesVozActivity::class.java))
        }

        // ----- Pantalla y accesibilidad -----
        findViewById<Button>(R.id.btnAccesibilidad).setOnClickListener {
            startActivity(Intent(this, AccesibilidadActivity::class.java))
        }

        // Casilla para mantener la pantalla encendida
        val chkPantalla = findViewById<CheckBox>(R.id.chkPantalla)
        chkPantalla.isChecked = Pantalla.encendidaActiva(this)
        chkPantalla.setOnCheckedChangeListener { _, marcado ->
            Pantalla.guardarEncendida(this, marcado)
            Pantalla.aplicarEncendida(this)
        }

        // ----- Seguridad -----
        findViewById<Button>(R.id.btnCambiarPin).setOnClickListener { pedirNuevoPin() }
        findViewById<Button>(R.id.btnDatosEmergencia).setOnClickListener {
            startActivity(Intent(this, DatosEmergenciaActivity::class.java))
        }

        // Casilla para permitir el botón Compartir en la barra de frase
        val chkCompartir = findViewById<CheckBox>(R.id.chkCompartir)
        chkCompartir.isChecked = Compartir.activo(this)
        chkCompartir.setOnCheckedChangeListener { _, marcado ->
            Compartir.guardarActivo(this, marcado)
        }

        // Bloquear o desbloquear la app (fijar pantalla)
        btnBloqueo = findViewById(R.id.btnBloqueo)
        btnBloqueo.setOnClickListener {
            if (Bloqueo.activo(this)) quitarBloqueo() else preguntarBloqueo()
        }

        // ----- Copia de seguridad -----
        findViewById<Button>(R.id.btnExportarCopia).setOnClickListener {
            crearCopia.launch(CopiaSeguridad.nombreSugerido())
        }
        findViewById<Button>(R.id.btnImportarCopia).setOnClickListener {
            abrirCopia.launch(arrayOf("*/*"))
        }

        // ----- Información -----
        // Repaso de la guía de bienvenida (no cambia nada, solo se vuelve a ver)
        findViewById<Button>(R.id.btnGuia).setOnClickListener {
            val intent = Intent(this, BienvenidaActivity::class.java)
            intent.putExtra(BienvenidaActivity.EXTRA_REPASO, true)
            startActivity(intent)
        }
        findViewById<Button>(R.id.btnAcercaDe).setOnClickListener {
            startActivity(Intent(this, AcercaDeActivity::class.java))
        }
    }

    // Al volver de otra pantalla: el botón de perfiles dice cuál está activo y el
    // botón de bloqueo dice si hay que bloquear o desbloquear
    override fun onResume() {
        super.onResume()
        btnPerfiles.text = getString(
            R.string.cuidador_perfiles, Perfiles.perfilActivo(this).nombre
        )
        actualizarBotonBloqueo()
    }

    // ---------- Bloqueo de la app ----------

    private fun actualizarBotonBloqueo() {
        btnBloqueo.setText(
            if (Bloqueo.activo(this)) R.string.bloqueo_quitar else R.string.bloqueo_activar
        )
    }

    // Explica qué va a pasar antes de bloquear
    private fun preguntarBloqueo() {
        AlertDialog.Builder(this)
            .setTitle(R.string.bloqueo_titulo)
            .setMessage(R.string.bloqueo_aviso)
            .setPositiveButton(R.string.bloqueo_continuar) { _, _ ->
                if (Bloqueo.activar(this)) {
                    // Se vuelve a la pantalla principal, ya con la app fijada
                    finish()
                } else {
                    Toast.makeText(this, R.string.bloqueo_error, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun quitarBloqueo() {
        if (Bloqueo.quitar(this)) {
            Toast.makeText(this, R.string.bloqueo_quitado, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.bloqueo_error, Toast.LENGTH_LONG).show()
        }
        actualizarBotonBloqueo()
    }

    // ---------- Copia de seguridad ----------

    private fun exportarCopia(uri: Uri) {
        Toast.makeText(this, R.string.copia_exportando, Toast.LENGTH_SHORT).show()
        val contexto = applicationContext
        Thread {
            val ok = CopiaSeguridad.exportar(contexto, uri)
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (ok) R.string.copia_exportada else R.string.copia_error,
                    Toast.LENGTH_LONG
                ).show()
            }
        }.start()
    }

    // Pregunta si se añaden los perfiles de la copia o se sustituye todo lo actual
    private fun preguntarModoCopia(uri: Uri) {
        val opciones = arrayOf(
            getString(R.string.copia_anadir),
            getString(R.string.copia_sustituir)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.copia_importar_titulo)
            .setItems(opciones) { _, posicion ->
                if (posicion == 0) {
                    importarCopia(uri, CopiaSeguridad.Modo.ANADIR)
                } else {
                    confirmarSustituir(uri)
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    // Sustituir borra lo que hay, así que se pide confirmación
    private fun confirmarSustituir(uri: Uri) {
        AlertDialog.Builder(this)
            .setMessage(R.string.copia_sustituir_aviso)
            .setPositiveButton(R.string.copia_continuar) { _, _ ->
                importarCopia(uri, CopiaSeguridad.Modo.SUSTITUIR)
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun importarCopia(uri: Uri, modo: CopiaSeguridad.Modo) {
        val contexto = applicationContext
        Thread {
            val resultado = CopiaSeguridad.importar(contexto, uri, modo)
            runOnUiThread {
                if (!resultado.ok) {
                    Toast.makeText(this, R.string.copia_error, Toast.LENGTH_LONG).show()
                } else {
                    val texto = if (resultado.omitidos > 0) {
                        getString(
                            R.string.copia_restaurada_omitidos,
                            resultado.perfiles, resultado.omitidos
                        )
                    } else {
                        getString(R.string.copia_restaurada, resultado.perfiles)
                    }
                    Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
                    // Se vuelve a la pantalla principal para que cargue los datos nuevos
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
            }
        }.start()
    }

    // Ventana para escribir el PIN nuevo (4 números, y que no sea demasiado fácil)
    private fun pedirNuevoPin() {
        val campo = EditText(this)
        campo.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        campo.hint = getString(R.string.pin_nuevo_hint)

        AlertDialog.Builder(this)
            .setTitle(R.string.pin_cambiar_titulo)
            .setView(campo)
            .setPositiveButton(R.string.guardar) { _, _ ->
                val nuevo = campo.text.toString()
                when {
                    nuevo.length != 4 ->
                        Toast.makeText(this, R.string.pin_4_numeros, Toast.LENGTH_SHORT).show()
                    Pin.esDebil(nuevo) ->
                        Toast.makeText(this, R.string.pin_debil, Toast.LENGTH_LONG).show()
                    else -> {
                        Pin.cambiar(this, nuevo)
                        Toast.makeText(this, R.string.pin_cambiado, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
}