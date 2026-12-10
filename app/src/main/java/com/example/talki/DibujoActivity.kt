package com.example.talki

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class DibujoActivity : AppCompatActivity() {

    companion object {
        // Archivo temporal donde se deja el dibujo para que lo recoja la otra pantalla
        const val ARCHIVO_RESULTADO = "dibujo_temporal.png"
        private const val TAG = "TALKI"
    }

    private lateinit var vista: VistaDibujo
    private lateinit var txtHerramienta: TextView
    private val circulos = mutableListOf<Pair<View, Int>>()

    // Cada color lleva el texto con su nombre (que cambia con el idioma) y su valor
    private val colores = listOf(
        R.string.color_negro to Color.parseColor("#000000"),
        R.string.color_rojo to Color.parseColor("#E53935"),
        R.string.color_naranja to Color.parseColor("#FB8C00"),
        R.string.color_amarillo to Color.parseColor("#FDD835"),
        R.string.color_verde to Color.parseColor("#43A047"),
        R.string.color_azul to Color.parseColor("#1E88E5"),
        R.string.color_marron to Color.parseColor("#6D4C41")
    )

    private var colorElegido = Color.BLACK
    private var nombreColorRes = R.string.color_negro
    private var nombreGrosorRes = R.string.grosor_medio

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dibujo)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        vista = findViewById(R.id.vistaDibujo)
        txtHerramienta = findViewById(R.id.txtHerramienta)

        crearPaletaDeColores()
        elegirGrosor(R.string.grosor_medio, 10f)

        findViewById<Button>(R.id.btnVolverDibujo).setOnClickListener { salir() }
        findViewById<Button>(R.id.btnFino).setOnClickListener { elegirGrosor(R.string.grosor_fino, 4f) }
        findViewById<Button>(R.id.btnMedio).setOnClickListener { elegirGrosor(R.string.grosor_medio, 10f) }
        findViewById<Button>(R.id.btnGrueso).setOnClickListener { elegirGrosor(R.string.grosor_grueso, 22f) }

        findViewById<Button>(R.id.btnGoma).setOnClickListener {
            // Alterna entre la goma y el pincel
            vista.borrando = !vista.borrando
            actualizarTexto()
        }
        findViewById<Button>(R.id.btnDeshacer).setOnClickListener { vista.deshacer() }
        findViewById<Button>(R.id.btnBorrarTodo).setOnClickListener { confirmarBorrarTodo() }
        findViewById<Button>(R.id.btnUsarDibujo).setOnClickListener { usarDibujo() }

        // El botón "atrás" del móvil también pregunta si hay algo dibujado
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                salir()
            }
        })
    }

    // Crea los círculos de colores
    private fun crearPaletaDeColores() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorColores)
        val densidad = resources.displayMetrics.density
        val tam = (44 * densidad).toInt()
        val margen = (4 * densidad).toInt()

        for ((nombreRes, valor) in colores) {
            val circulo = View(this)
            circulo.layoutParams = LinearLayout.LayoutParams(tam, tam).apply {
                setMargins(margen, margen, margen, margen)
            }
            circulo.contentDescription = getString(nombreRes)
            circulo.isFocusable = true
            circulo.setOnClickListener {
                colorElegido = valor
                nombreColorRes = nombreRes
                vista.color = valor
                vista.borrando = false
                marcarColor()
                actualizarTexto()
            }
            contenedor.addView(circulo)
            circulos.add(Pair(circulo, valor))
        }
        vista.color = colorElegido
        marcarColor()
    }

    // Dibuja cada círculo con su color y un borde más grueso en el elegido
    private fun marcarColor() {
        val densidad = resources.displayMetrics.density
        for ((circulo, valor) in circulos) {
            val fondo = GradientDrawable()
            fondo.shape = GradientDrawable.OVAL
            fondo.setColor(valor)
            if (valor == colorElegido) {
                fondo.setStroke((4 * densidad).toInt(), Color.parseColor("#1E2250"))
            } else {
                fondo.setStroke((1 * densidad).toInt(), Color.parseColor("#9E9E9E"))
            }
            circulo.background = fondo
        }
    }

    private fun elegirGrosor(nombreRes: Int, dp: Float) {
        nombreGrosorRes = nombreRes
        vista.grosor = dp * resources.displayMetrics.density
        actualizarTexto()
    }

    private fun actualizarTexto() {
        val grosor = getString(nombreGrosorRes)
        txtHerramienta.text = if (vista.borrando) {
            getString(R.string.dibujo_herramienta_goma, grosor)
        } else {
            getString(R.string.dibujo_herramienta_pincel, grosor, getString(nombreColorRes))
        }
    }

    private fun confirmarBorrarTodo() {
        if (vista.estaVacio()) return
        AlertDialog.Builder(this)
            .setTitle(R.string.dibujo_borrar_todo_titulo)
            .setMessage(R.string.dibujo_borrar_todo_mensaje)
            .setPositiveButton(R.string.borrar) { _, _ -> vista.borrarTodo() }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    // Guarda el dibujo en un archivo temporal y vuelve a la pantalla anterior
    private fun usarDibujo() {
        if (vista.estaVacio()) {
            Toast.makeText(this, R.string.dibujo_vacio, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val imagen = vista.exportar()
            val archivo = File(cacheDir, ARCHIVO_RESULTADO)
            FileOutputStream(archivo).use { salida ->
                imagen.compress(Bitmap.CompressFormat.PNG, 100, salida)
            }
            setResult(Activity.RESULT_OK)
            finish()
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido guardar el dibujo", e)
            Toast.makeText(this, R.string.dibujo_err_guardar, Toast.LENGTH_LONG).show()
        }
    }

    // Si hay algo dibujado, pregunta antes de salir
    private fun salir() {
        if (vista.estaVacio()) {
            finish()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.dibujo_salir_titulo)
            .setMessage(R.string.dibujo_salir_mensaje)
            .setPositiveButton(R.string.dibujo_salir_si) { _, _ -> finish() }
            .setNegativeButton(R.string.dibujo_seguir, null)
            .show()
    }
}