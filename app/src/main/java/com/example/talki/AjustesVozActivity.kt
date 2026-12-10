package com.example.talki

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.widget.Button
import android.widget.CheckBox
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class AjustesVozActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var textToSpeech: TextToSpeech
    private var motorListo = false

    private lateinit var txtVelocidad: TextView
    private lateinit var txtTono: TextView
    private lateinit var txtVozActual: TextView
    private lateinit var sbVelocidad: SeekBar
    private lateinit var sbTono: SeekBar
    private lateinit var chkConjugar: CheckBox
    private lateinit var rgArticulos: RadioGroup

    // Voces del idioma actual que funcionan sin conexión
    private var voces: List<Voice> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes_voz)
        Pantalla.ajustarBordes(this, conTeclado = false)

        textToSpeech = TextToSpeech(this, this)

        txtVelocidad = findViewById(R.id.txtVelocidad)
        txtTono = findViewById(R.id.txtTono)
        txtVozActual = findViewById(R.id.txtVozActual)
        sbVelocidad = findViewById(R.id.sbVelocidad)
        sbTono = findViewById(R.id.sbTono)
        chkConjugar = findViewById(R.id.chkConjugar)
        rgArticulos = findViewById(R.id.rgArticulos)

        findViewById<Button>(R.id.btnVolverVoz).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnProbarVoz).setOnClickListener { probar() }
        findViewById<Button>(R.id.btnElegirVoz).setOnClickListener { mostrarVoces() }
        findViewById<Button>(R.id.btnRestablecerVoz).setOnClickListener {
            AjustesVoz.restablecer(this)
            mostrarValoresGuardados()
            Toast.makeText(this, R.string.voz_restablecida, Toast.LENGTH_SHORT).show()
        }

        // ----- Selector de idioma -----
        val rgIdioma = findViewById<RadioGroup>(R.id.rgIdioma)
        rgIdioma.check(if (Idioma.codigo(this) == "en") R.id.rbIngles else R.id.rbEspanol)
        rgIdioma.setOnCheckedChangeListener { _, id ->
            val nuevo = if (id == R.id.rbIngles) "en" else "es"
            if (nuevo != Idioma.codigo(this)) {
                // La frase de la barra tiene los nombres del idioma anterior: se vacía
                Frase.items.clear()
                // Android vuelve a crear las pantallas con el idioma nuevo
                Idioma.cambiar(nuevo)
            }
        }

        mostrarValoresGuardados()

        // Los listeners se ponen DESPUÉS de colocar las barras, la casilla y los
        // botones de opción, para que al colocarlos no se guarde nada sin querer.
        sbVelocidad.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val valor = valorDe(progress)
                txtVelocidad.text = getString(R.string.velocidad_valor, formato(valor))
                if (fromUser) AjustesVoz.guardarVelocidad(this@AjustesVozActivity, valor)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        sbTono.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val valor = valorDe(progress)
                txtTono.text = getString(R.string.tono_valor, formato(valor))
                if (fromUser) AjustesVoz.guardarTono(this@AjustesVozActivity, valor)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        chkConjugar.setOnCheckedChangeListener { _, marcado ->
            AjustesVoz.guardarConjugar(this, marcado)
        }

        rgArticulos.setOnCheckedChangeListener { _, id ->
            val valor = when (id) {
                R.id.rbArtDefinido -> 1
                R.id.rbArtIndefinido -> 2
                else -> 0
            }
            AjustesVoz.guardarArticulos(this, valor)
        }
    }

    // De la posición de la barra (0, 1, 2...) al valor real (0,5, 0,6, 0,7...)
    private fun valorDe(progreso: Int): Float = Math.round((0.5f + progreso * 0.1f) * 10f) / 10f

    private fun progresoDe(valor: Float): Int = Math.round((valor - 0.5f) / 0.1f)

    // Un decimal, con coma en español y con punto en inglés
    private fun formato(valor: Float): String = "%.1f".format(Idioma.locale(this), valor)

    private fun mostrarValoresGuardados() {
        val velocidad = AjustesVoz.velocidad(this)
        val tono = AjustesVoz.tono(this)
        sbVelocidad.progress = progresoDe(velocidad)
        sbTono.progress = progresoDe(tono)
        txtVelocidad.text = getString(R.string.velocidad_valor, formato(velocidad))
        txtTono.text = getString(R.string.tono_valor, formato(tono))
        chkConjugar.isChecked = AjustesVoz.conjugar(this)
        rgArticulos.check(
            when (AjustesVoz.articulos(this)) {
                1 -> R.id.rbArtDefinido
                2 -> R.id.rbArtIndefinido
                else -> R.id.rbArtNinguno
            }
        )
        mostrarVozActual()
    }

    // Nombres fáciles de leer: "Voz 1 (España)", "Voz 2 (España)"...
    private fun etiquetas(): List<String> {
        val idioma = Idioma.codigo(this)
        val porDefecto = getString(
            if (idioma == "en") R.string.nombre_ingles else R.string.nombre_espanol
        )
        val contador = mutableMapOf<String, Int>()
        return voces.map { voz ->
            val pais = voz.locale.getDisplayCountry(Idioma.locale(this)).ifEmpty { porDefecto }
            val numero = (contador[pais] ?: 0) + 1
            contador[pais] = numero
            getString(R.string.voz_etiqueta, numero, pais)
        }
    }

    private fun mostrarVozActual() {
        val guardada = AjustesVoz.voz(this)
        val posicion = voces.indexOfFirst { it.name == guardada }
        txtVozActual.text = if (guardada.isNotEmpty() && posicion >= 0) {
            getString(R.string.voz_actual, etiquetas()[posicion])
        } else {
            getString(R.string.voz_predeterminada)
        }
    }

    private fun mostrarVoces() {
        if (voces.isEmpty()) {
            Toast.makeText(this, R.string.voz_sin_otras, Toast.LENGTH_LONG).show()
            return
        }
        val nombres = etiquetas().toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.voz_elegir)
            .setItems(nombres) { _, posicion ->
                AjustesVoz.guardarVoz(this, voces[posicion].name)
                mostrarVozActual()
                probar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun probar() {
        if (!motorListo) {
            Toast.makeText(this, R.string.voz_no_lista, Toast.LENGTH_SHORT).show()
            return
        }
        textToSpeech.setSpeechRate(AjustesVoz.velocidad(this))
        textToSpeech.setPitch(AjustesVoz.tono(this))

        val nombre = AjustesVoz.voz(this)
        if (nombre.isNotEmpty()) {
            val voz = textToSpeech.voices?.firstOrNull { it.name == nombre }
            if (voz != null) textToSpeech.voice = voz
        } else {
            textToSpeech.language = Idioma.locale(this)
        }

        textToSpeech.speak(getString(R.string.voz_frase_prueba), TextToSpeech.QUEUE_FLUSH, null, null)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            motorListo = true
            textToSpeech.language = Idioma.locale(this)
            val idioma = Idioma.codigo(this)
            voces = (textToSpeech.voices ?: emptySet())
                .filter { it.locale.language == idioma && !it.isNetworkConnectionRequired }
                .sortedWith(compareBy({ it.locale.country }, { it.name }))
            mostrarVozActual()
        }
    }

    override fun onDestroy() {
        textToSpeech.stop()
        textToSpeech.shutdown()
        super.onDestroy()
    }
}