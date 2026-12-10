package com.example.talki

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Pantalla del cuidador para rellenar los datos de emergencia del perfil actual.
class DatosEmergenciaActivity : AppCompatActivity() {

    private lateinit var etNombre: EditText
    private lateinit var etInfo: EditText
    private lateinit var etC1Nombre: EditText
    private lateinit var etC1Tel: EditText
    private lateinit var etC2Nombre: EditText
    private lateinit var etC2Tel: EditText
    private lateinit var chkBoton: CheckBox

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_datos_emergencia)
        Pantalla.ajustarBordes(this)
        Pantalla.aplicarEncendida(this)

        etNombre = findViewById(R.id.etNombreEmerg)
        etInfo = findViewById(R.id.etInfoEmerg)
        etC1Nombre = findViewById(R.id.etC1Nombre)
        etC1Tel = findViewById(R.id.etC1Tel)
        etC2Nombre = findViewById(R.id.etC2Nombre)
        etC2Tel = findViewById(R.id.etC2Tel)
        chkBoton = findViewById(R.id.chkBotonEmerg)

        // Lo que ya hay guardado
        etNombre.setText(Emergencia.nombre(this))
        etInfo.setText(Emergencia.info(this))
        val c1 = Emergencia.contacto1(this)
        val c2 = Emergencia.contacto2(this)
        etC1Nombre.setText(c1.nombre)
        etC1Tel.setText(c1.telefono)
        etC2Nombre.setText(c2.nombre)
        etC2Tel.setText(c2.telefono)
        chkBoton.isChecked = Emergencia.botonActivo(this)

        findViewById<Button>(R.id.btnVolverDatosEmerg).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnGuardarEmerg).setOnClickListener { guardar() }
        findViewById<Button>(R.id.btnProbarEmerg).setOnClickListener {
            if (guardar()) startActivity(Intent(this, EmergenciaActivity::class.java))
        }
    }

    // Devuelve true si se ha guardado y false si algún teléfono no es válido
    private fun guardar(): Boolean {
        val tel1 = etC1Tel.text.toString().trim()
        val tel2 = etC2Tel.text.toString().trim()

        if ((tel1.isNotEmpty() && !Emergencia.tieneCifrasSuficientes(tel1)) ||
            (tel2.isNotEmpty() && !Emergencia.tieneCifrasSuficientes(tel2))
        ) {
            Toast.makeText(this, R.string.datos_emerg_telefono_malo, Toast.LENGTH_LONG).show()
            return false
        }

        Emergencia.guardar(
            this,
            etNombre.text.toString(),
            etInfo.text.toString(),
            Emergencia.Contacto(etC1Nombre.text.toString(), tel1),
            Emergencia.Contacto(etC2Nombre.text.toString(), tel2)
        )
        Emergencia.guardarBoton(this, chkBoton.isChecked)
        Toast.makeText(this, R.string.datos_emerg_guardado, Toast.LENGTH_SHORT).show()
        return true
    }
}