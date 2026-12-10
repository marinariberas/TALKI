package com.example.talki

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.widget.TextViewCompat

// Tamaño de las tarjetas y de la letra, configurables en Accesibilidad.
// Se parte de los tamaños de siempre (dimens.xml, que ya cambian en horizontal y en
// tablet) y se multiplican por la escala elegida.
object Tamanos {

    private const val PREFS = "talki_prefs"
    private const val K_TARJETA = "tam_tarjeta"
    private const val K_LETRA = "tam_letra"

    // Cada posición de la barra es una escala
    val ESCALAS_TARJETA = floatArrayOf(0.7f, 0.85f, 1.0f, 1.25f, 1.5f)
    val ESCALAS_LETRA = floatArrayOf(0.85f, 1.0f, 1.25f, 1.5f)

    const val PASO_TARJETA_NORMAL = 2
    const val PASO_LETRA_NORMAL = 1

    // Espacio que ocupan dos líneas de texto, en veces el tamaño de la letra
    private const val ESPACIO_TEXTO = 2.4f

    private fun prefs(context: Context) =
        Perfiles.prefs(context)

    fun pasoTarjeta(context: Context): Int =
        prefs(context).getInt(K_TARJETA, PASO_TARJETA_NORMAL).coerceIn(0, ESCALAS_TARJETA.size - 1)

    fun pasoLetra(context: Context): Int =
        prefs(context).getInt(K_LETRA, PASO_LETRA_NORMAL).coerceIn(0, ESCALAS_LETRA.size - 1)

    fun guardarPasoTarjeta(context: Context, paso: Int) {
        prefs(context).edit().putInt(K_TARJETA, paso).apply()
    }

    fun guardarPasoLetra(context: Context, paso: Int) {
        prefs(context).edit().putInt(K_LETRA, paso).apply()
    }

    fun escalaTarjeta(context: Context): Float = ESCALAS_TARJETA[pasoTarjeta(context)]

    fun escalaLetra(context: Context): Float = ESCALAS_LETRA[pasoLetra(context)]

    // ---------- Medidas en píxeles ----------

    // Alto de la tarjeta: crece con la escala de la tarjeta y deja sitio al texto si se agranda
    fun altoPx(context: Context): Int {
        val r = context.resources
        val s = escalaTarjeta(context)
        val l = escalaLetra(context)
        val altoBase = r.getDimension(R.dimen.alto_tarjeta)
        val textoBase = r.getDimension(R.dimen.texto_tarjeta)
        return (altoBase * s + ESPACIO_TEXTO * textoBase * s * (l - 1f)).toInt()
    }

    fun imagenPx(context: Context): Int =
        (context.resources.getDimension(R.dimen.tam_imagen) * escalaTarjeta(context)).toInt()

    fun textoMaxPx(context: Context): Float =
        context.resources.getDimension(R.dimen.texto_tarjeta) *
                escalaTarjeta(context) * escalaLetra(context)

    // Ancho aproximado de una tarjeta en dp, para calcular cuántas columnas caben
    fun anchoTarjetaDp(context: Context): Float {
        val base = if (context.resources.configuration.smallestScreenWidthDp >= 600) 200f else 160f
        return base * escalaTarjeta(context)
    }

    // Aplica los tamaños a una tarjeta ya creada
    fun aplicar(context: Context, tarjeta: View, imagen: ImageView, texto: TextView) {
        val paramsTarjeta = tarjeta.layoutParams
        if (paramsTarjeta != null) {
            paramsTarjeta.height = altoPx(context)
            tarjeta.layoutParams = paramsTarjeta
        }

        val paramsImagen = imagen.layoutParams
        if (paramsImagen != null) {
            val lado = imagenPx(context)
            paramsImagen.width = lado
            paramsImagen.height = lado
            imagen.layoutParams = paramsImagen
        }

        val maximo = textoMaxPx(context).toInt().coerceAtLeast(10)
        val minimo = (maximo * 0.6f).toInt().coerceAtLeast(8)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
            texto, minimo, maximo, 1, TypedValue.COMPLEX_UNIT_PX
        )
    }
}