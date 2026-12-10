package com.example.talki

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

// Menú del Modo cuidador, organizado por secciones.
class CuidadorActivity : AppCompatActivity() {

    private lateinit var btnPerfiles: Button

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

    // Al volver de la pantalla de perfiles, el botón dice cuál es el perfil activo
    override fun onResume() {
        super.onResume()
        btnPerfiles.text = getString(
            R.string.cuidador_perfiles, Perfiles.perfilActivo(this).nombre
        )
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