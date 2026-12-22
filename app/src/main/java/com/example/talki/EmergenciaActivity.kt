package com.example.talki

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Pantalla de emergencia: dice el mensaje de ayuda, enseña la información y abre el
// teléfono con el número escrito. Nunca llama sola: hay que pulsar llamar en el teléfono.
class EmergenciaActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private companion object {
        const val TAG = "TALKI"
    }

    private lateinit var textToSpeech: TextToSpeech
    private var motorListo = false
    private var vozDisponible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_emergencia)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        textToSpeech = TextToSpeech(this, this)

        findViewById<Button>(R.id.btnVolverEmergencia).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnDecirAyuda).setOnClickListener {
            decir(Emergencia.mensaje(this))
        }

        // La información, en grande, para enseñársela a quien ayude
        val tarjeta = findViewById<TextView>(R.id.txtTarjetaEmergencia)
        tarjeta.text = Emergencia.tarjeta(this)
        Tema.estilizarTarjeta(this, tarjeta, Color.parseColor("#FFF3E0"), 3f)

        // Un botón de llamada por cada contacto con teléfono
        val contenedor = findViewById<LinearLayout>(R.id.contenedorLlamadas)
        val margen = (8 * resources.displayMetrics.density).toInt()
        for (contacto in Emergencia.contactos(this)) {
            val boton = Button(this)
            boton.isAllCaps = false
            boton.textSize = 18f
            val quien = if (contacto.nombre.isBlank()) contacto.telefono else contacto.nombre
            boton.text = getString(R.string.emergencia_llamar_a, quien)
            boton.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, margen, 0, 0) }
            boton.setOnClickListener { marcar(contacto.telefono) }
            contenedor.addView(boton)
        }

        findViewById<Button>(R.id.btnLlamar112).setOnClickListener { marcar("112") }
    }

    // El motor de voz está listo: se elige el idioma de la aplicación
    override fun onInit(estado: Int) {
        if (estado != TextToSpeech.SUCCESS) {
            Log.e(TAG, "No se ha podido iniciar la voz en la pantalla de emergencia")
            return
        }
        val resultado = textToSpeech.setLanguage(Idioma.locale(this))
        vozDisponible = resultado != TextToSpeech.LANG_MISSING_DATA &&
                resultado != TextToSpeech.LANG_NOT_SUPPORTED
        motorListo = true
    }

    private fun decir(texto: String) {
        if (!motorListo || !vozDisponible) {
            Toast.makeText(this, R.string.voz_no_idioma, Toast.LENGTH_LONG).show()
            return
        }
        try {
            textToSpeech.setSpeechRate(AjustesVoz.velocidad(this))
            textToSpeech.setPitch(AjustesVoz.tono(this))
            textToSpeech.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "emergencia")
        } catch (e: Exception) {
            Log.e(TAG, "Error al decir el mensaje de emergencia", e)
        }
    }

    // Abre el teléfono con el número escrito, sin llamar: hay que confirmar allí.
    // Si la app está bloqueada (fijar pantalla), Android no deja abrir otras apps,
    // así que en una emergencia se quita el bloqueo antes de abrir el teléfono.
    private fun marcar(telefono: String) {
        val numero = Emergencia.numeroParaMarcar(telefono)

        if (Bloqueo.activo(this)) {
            Bloqueo.quitar(this)
            Toast.makeText(this, R.string.emergencia_bloqueo_quitado, Toast.LENGTH_LONG).show()
            // Se espera un momento a que Android termine de quitar el bloqueo
            window.decorView.postDelayed({ abrirMarcador(numero) }, 500)
        } else {
            abrirMarcador(numero)
        }
    }

    private fun abrirMarcador(numero: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", numero, null)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.emergencia_sin_marcador, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        textToSpeech.stop()
        textToSpeech.shutdown()
        super.onDestroy()
    }
}