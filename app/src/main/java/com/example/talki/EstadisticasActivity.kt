package com.example.talki

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Locale

// Pantalla del cuidador con las estadísticas de uso del perfil activo.
class EstadisticasActivity : AppCompatActivity() {

    private lateinit var contenido: View
    private lateinit var txtSinDatos: TextView
    private lateinit var txtResumen: TextView
    private lateinit var grafico: LinearLayout
    private lateinit var listaUsados: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_estadisticas)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        contenido = findViewById(R.id.contenidoEstadisticas)
        txtSinDatos = findViewById(R.id.txtSinDatosEstadisticas)
        txtResumen = findViewById(R.id.txtResumenEstadisticas)
        grafico = findViewById(R.id.graficoEstadisticas)
        listaUsados = findViewById(R.id.listaUsados)

        findViewById<Button>(R.id.btnVolverEstadisticas).setOnClickListener { finish() }
        findViewById<TextView>(R.id.txtPerfilEstadisticas).text =
            getString(R.string.est_perfil, Perfiles.perfilActivo(this).nombre)

        val chk = findViewById<CheckBox>(R.id.chkEstadisticas)
        chk.isChecked = Estadisticas.activas(this)
        chk.setOnCheckedChangeListener { _, marcado -> Estadisticas.guardarActivas(this, marcado) }

        findViewById<Button>(R.id.btnBorrarEstadisticas).setOnClickListener { confirmarBorrado() }
    }

    override fun onResume() {
        super.onResume()
        mostrar()
    }

    private fun mostrar() {
        val r = Estadisticas.resumen(this)
        val hayDatos = r.frasesTotal > 0 || r.pictogramasTotal > 0

        contenido.visibility = if (hayDatos) View.VISIBLE else View.GONE
        txtSinDatos.visibility = if (hayDatos) View.GONE else View.VISIBLE
        if (!hayDatos) return

        txtResumen.text = getString(
            R.string.est_resumen,
            r.frasesHoy, r.frasesSemana, r.frasesTotal, r.pictogramasTotal
        )
        dibujarGrafico(r.ultimosDias)
        dibujarUsados(r.masUsados)
    }

    // Barras: las frases dichas cada uno de los últimos 7 días
    private fun dibujarGrafico(dias: List<Estadisticas.Dia>) {
        grafico.removeAllViews()
        val d = resources.displayMetrics.density
        val alturaMaxima = (120 * d).toInt()
        val maximo = maxOf(1, dias.maxOf { it.frases })
        val entrada = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val salida = SimpleDateFormat("EEE", Idioma.locale(this))

        for (dia in dias) {
            val columna = LinearLayout(this)
            columna.orientation = LinearLayout.VERTICAL
            columna.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            columna.layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )

            val numero = TextView(this)
            numero.text = dia.frases.toString()
            numero.textSize = 14f
            numero.gravity = Gravity.CENTER

            val barra = View(this)
            barra.setBackgroundColor(Color.parseColor("#4F8EF7"))
            val alto = maxOf((4 * d).toInt(), dia.frases * alturaMaxima / maximo)
            barra.layoutParams = LinearLayout.LayoutParams((24 * d).toInt(), alto)

            val etiqueta = TextView(this)
            etiqueta.text = try {
                salida.format(entrada.parse(dia.fecha)!!)
            } catch (e: Exception) {
                dia.fecha.takeLast(2)
            }
            etiqueta.textSize = 12f
            etiqueta.gravity = Gravity.CENTER

            columna.addView(numero)
            columna.addView(barra)
            columna.addView(etiqueta)
            grafico.addView(columna)
        }
    }

    // Lista de los pictogramas más usados, con su imagen y el número de veces
    private fun dibujarUsados(usos: List<Estadisticas.Uso>) {
        listaUsados.removeAllViews()
        val d = resources.displayMetrics.density
        val nombres = PictogramaRepo.cargarTodos(this).associateBy { it.imagen }

        for (uso in usos) {
            val fila = LinearLayout(this)
            fila.orientation = LinearLayout.HORIZONTAL
            fila.gravity = Gravity.CENTER_VERTICAL
            fila.setPadding(0, (4 * d).toInt(), 0, (4 * d).toInt())

            val imagen = ImageView(this)
            imagen.layoutParams = LinearLayout.LayoutParams((48 * d).toInt(), (48 * d).toInt())
            imagen.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            Imagenes.poner(this, imagen, uso.imagen)
            Tema.estilizarImagen(this, imagen)

            val nombre = TextView(this)
            nombre.text = nombres[uso.imagen]?.nombre ?: uso.imagen
            nombre.textSize = 18f
            nombre.layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginStart = (12 * d).toInt() }

            val veces = TextView(this)
            veces.text = getString(R.string.est_veces, uso.veces)
            veces.textSize = 18f
            veces.setTypeface(null, Typeface.BOLD)

            fila.addView(imagen)
            fila.addView(nombre)
            fila.addView(veces)
            listaUsados.addView(fila)
        }
    }

    private fun confirmarBorrado() {
        AlertDialog.Builder(this)
            .setMessage(R.string.est_borrar_aviso)
            .setPositiveButton(R.string.est_borrar_confirmar) { _, _ ->
                Estadisticas.borrar(this)
                Toast.makeText(this, R.string.est_borrado, Toast.LENGTH_SHORT).show()
                mostrar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
}