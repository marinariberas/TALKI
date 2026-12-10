package com.example.talki

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class AccesibilidadActivity : AppCompatActivity() {

    private lateinit var txtPausa: TextView
    private lateinit var txtContador: TextView
    private lateinit var txtTarjetas: TextView
    private lateinit var txtLetra: TextView
    private lateinit var contenedorPrevia: FrameLayout
    private var aceptadas = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_accesibilidad)
        Pantalla.ajustarBordes(this, conTeclado = false)

        txtPausa = findViewById(R.id.txtPausa)
        txtContador = findViewById(R.id.txtContador)
        txtTarjetas = findViewById(R.id.txtTarjetas)
        txtLetra = findViewById(R.id.txtLetra)
        contenedorPrevia = findViewById(R.id.contenedorPrevia)
        val sbPausa = findViewById<SeekBar>(R.id.sbPausa)
        val chkVibrar = findViewById<CheckBox>(R.id.chkVibrar)
        val sbTarjetas = findViewById<SeekBar>(R.id.sbTarjetas)
        val sbLetra = findViewById<SeekBar>(R.id.sbLetra)

        findViewById<Button>(R.id.btnVolverAcceso).setOnClickListener { finish() }

        // La barra de la pausa va de 0 a 8: cada paso son 250 ms (de 0 a 2 segundos)
        val pasoActual = (AjustesAcceso.pausaMs(this) / 250L).toInt()
        sbPausa.progress = pasoActual
        ponerTextoPausa(pasoActual)

        chkVibrar.isChecked = AjustesAcceso.vibrarActivo(this)

        // Vista ampliada del pictograma al pulsarlo
        val chkAmpliado = findViewById<CheckBox>(R.id.chkAmpliado)
        chkAmpliado.isChecked = Ampliado.activo(this)
        chkAmpliado.setOnCheckedChangeListener { _, marcado ->
            Ampliado.guardar(this, marcado)
        }
        actualizarContador()

        // ----- Tema y contraste -----
        val seccionTema = findViewById<View>(R.id.seccionTema)
        val rgTema = findViewById<RadioGroup>(R.id.rgTema)
        if (!Tema.soportado()) {
            // En Android 9 o anterior no se puede cambiar el tema
            seccionTema.visibility = View.GONE
        }
        rgTema.check(
            when (Tema.modo(this)) {
                Tema.SUAVE -> R.id.rbTemaSuave
                Tema.CLARO -> R.id.rbTemaClaro
                Tema.OSCURO -> R.id.rbTemaOscuro
                else -> R.id.rbTemaNormal
            }
        )
        rgTema.setOnCheckedChangeListener { _, id ->
            val nuevo = when (id) {
                R.id.rbTemaSuave -> Tema.SUAVE
                R.id.rbTemaClaro -> Tema.CLARO
                R.id.rbTemaOscuro -> Tema.OSCURO
                else -> Tema.NORMAL
            }
            if (nuevo != Tema.modo(this)) {
                Tema.guardarModo(this, nuevo)
                // Esta pantalla se crea de nuevo con los colores nuevos; las demás
                // lo hacen solas al volver a ellas
                recreate()
            }
        }

        // Tamaños: se colocan las barras antes de poner los listeners
        sbTarjetas.progress = Tamanos.pasoTarjeta(this)
        sbLetra.progress = Tamanos.pasoLetra(this)
        ponerTextosTamanos()
        actualizarVistaPrevia()

        sbPausa.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                ponerTextoPausa(progress)
                if (fromUser) AjustesAcceso.guardarPausaMs(this@AccesibilidadActivity, progress * 250L)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        sbTarjetas.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    Tamanos.guardarPasoTarjeta(this@AccesibilidadActivity, progress)
                    ponerTextosTamanos()
                    actualizarVistaPrevia()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        sbLetra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    Tamanos.guardarPasoLetra(this@AccesibilidadActivity, progress)
                    ponerTextosTamanos()
                    actualizarVistaPrevia()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        chkVibrar.setOnCheckedChangeListener { _, marcado ->
            AjustesAcceso.guardarVibrar(this, marcado)
        }

        // Zona de prueba: cuenta las pulsaciones que se aceptan con la pausa elegida
        findViewById<Button>(R.id.btnProbarToque).setOnClickListener { boton ->
            if (AjustesAcceso.aceptarToque(this)) {
                aceptadas++
                AjustesAcceso.vibrar(this, boton)
                actualizarContador()
            }
        }
    }

    // Escribe el texto de la pausa: "desactivada" o los segundos elegidos
    private fun ponerTextoPausa(paso: Int) {
        txtPausa.text = if (paso == 0) {
            getString(R.string.acceso_pausa_desactivada)
        } else {
            val segundos = "%.2f".format(Idioma.locale(this), paso * 0.25)
            getString(R.string.acceso_pausa_valor, segundos)
        }
    }

    // Escribe cuántas pulsaciones se han aceptado en la zona de prueba
    private fun actualizarContador() {
        txtContador.text = getString(R.string.acceso_contador, aceptadas)
    }

    // Escribe los nombres de los tamaños elegidos ("Grandes", "Normal"...)
    private fun ponerTextosTamanos() {
        val tarjetas = resources.getStringArray(R.array.tam_tarjetas_nombres)
        val letras = resources.getStringArray(R.array.tam_letra_nombres)
        txtTarjetas.text = getString(
            R.string.acceso_tarjetas_valor, tarjetas[Tamanos.pasoTarjeta(this)]
        )
        txtLetra.text = getString(
            R.string.acceso_letra_valor, letras[Tamanos.pasoLetra(this)]
        )
    }

    // Dibuja una tarjeta de ejemplo con los tamaños y los colores elegidos
    private fun actualizarVistaPrevia() {
        contenedorPrevia.removeAllViews()

        val vista = layoutInflater.inflate(R.layout.item_pictograma, contenedorPrevia, false)
        val imagen = vista.findViewById<ImageView>(R.id.imgPictograma)
        val texto = vista.findViewById<TextView>(R.id.txtPictograma)

        texto.text = PictogramaRepo.cargarTodos(this)
            .firstOrNull { it.imagen == "agua" }?.nombre ?: "Agua"
        Imagenes.poner(this, imagen, "agua")

        Tema.estilizarTarjeta(this, vista.findViewById(R.id.tarjeta), Color.parseColor("#FFF3E0"))
        Tema.estilizarImagen(this, imagen)

        Tamanos.aplicar(this, vista, imagen, texto)

        val ancho = (Tamanos.anchoTarjetaDp(this) * resources.displayMetrics.density).toInt()
        contenedorPrevia.addView(vista, FrameLayout.LayoutParams(ancho, Tamanos.altoPx(this)))
    }
}