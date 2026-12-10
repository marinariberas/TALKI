package com.example.talki

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.widget.ImageView

// Tema de colores de la app: normal, alto contraste claro, alto contraste oscuro
// o modo oscuro suave (descansa la vista, sin contraste extremo).
// El estilo de Android lo aplica TalkiApp a cada pantalla (necesita Android 10 o más).
// Aquí están los colores de los sitios que llevan color fijo: tarjetas, barra de frase
// y filas de las listas.
object Tema {

    const val NORMAL = 0
    const val CLARO = 1
    const val OSCURO = 2
    const val SUAVE = 3

    private const val PREFS = "talki_prefs"
    private const val K_TEMA = "tema_contraste"

    private val AMARILLO = Color.parseColor("#FFD400")

    // Colores del modo oscuro suave
    private val SUAVE_TARJETA = Color.parseColor("#2B2E35")
    private val SUAVE_BORDE = Color.parseColor("#5A5F6B")
    private val SUAVE_FILA = Color.parseColor("#2B2E35")
    private val SUAVE_BARRA = Color.parseColor("#263A2D")
    private val SUAVE_BARRA_BORDE = Color.parseColor("#6FAF82")
    private val SUAVE_ESTRELLA = Color.parseColor("#FFC857")

    // ¿Puede este móvil cambiar el tema? (Android 10 o superior)
    fun soportado(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun modo(context: Context): Int {
        if (!soportado()) return NORMAL
        return Perfiles.prefs(context)
            .getInt(K_TEMA, NORMAL).coerceIn(NORMAL, SUAVE)
    }

    fun guardarModo(context: Context, valor: Int) {
        Perfiles.prefs(context)
            .edit().putInt(K_TEMA, valor).apply()
    }

    // El estilo de Android que corresponde a cada modo (null = el de siempre)
    fun estilo(modo: Int): Int? = when (modo) {
        CLARO -> R.style.TalkiAltoContrasteClaro
        OSCURO -> R.style.TalkiAltoContrasteOscuro
        SUAVE -> R.style.TalkiOscuroSuave
        else -> null
    }

    private fun dp(context: Context, valor: Float): Int =
        (valor * context.resources.displayMetrics.density).toInt()

    private fun rectangulo(
        context: Context, relleno: Int, borde: Int, bordeDp: Float, radioDp: Float
    ): GradientDrawable {
        val forma = GradientDrawable()
        forma.shape = GradientDrawable.RECTANGLE
        forma.setColor(relleno)
        forma.cornerRadius = dp(context, radioDp).toFloat()
        if (bordeDp > 0f) forma.setStroke(dp(context, bordeDp), borde)
        return forma
    }

    // Tarjeta redondeada (categorías, pictogramas, miniaturas, frases guardadas).
    // colorNormal es el color suave de siempre; en alto contraste se cambia por blanco
    // o negro con un borde grueso; en el modo suave, gris oscuro con borde fino.
    fun estilizarTarjeta(context: Context, tarjeta: View, colorNormal: Int?, bordeDp: Float = 4f) {
        when (modo(context)) {
            CLARO -> {
                tarjeta.background = rectangulo(context, Color.WHITE, Color.BLACK, bordeDp, 20f)
                tarjeta.backgroundTintList = null
            }
            OSCURO -> {
                tarjeta.background = rectangulo(context, Color.BLACK, AMARILLO, bordeDp, 20f)
                tarjeta.backgroundTintList = null
            }
            SUAVE -> {
                tarjeta.background = rectangulo(context, SUAVE_TARJETA, SUAVE_BORDE, 2f, 20f)
                tarjeta.backgroundTintList = null
            }
            else -> {
                tarjeta.setBackgroundResource(R.drawable.fondo_tarjeta)
                tarjeta.backgroundTintList =
                    if (colorNormal != null) ColorStateList.valueOf(colorNormal) else null
            }
        }
    }

    // Fila rectangular de una lista (Modo cuidador)
    fun estilizarFila(context: Context, fila: View) {
        when (modo(context)) {
            CLARO -> fila.background = rectangulo(context, Color.WHITE, Color.BLACK, 2f, 8f)
            OSCURO -> fila.background = rectangulo(context, Color.BLACK, AMARILLO, 2f, 8f)
            SUAVE -> fila.background = rectangulo(context, SUAVE_FILA, SUAVE_BORDE, 1f, 8f)
            else -> fila.setBackgroundColor(Color.parseColor("#F5F5F5"))
        }
    }

    // Barra de arriba donde se forma la frase
    fun estilizarBarra(context: Context, barra: View) {
        when (modo(context)) {
            CLARO -> barra.background = rectangulo(context, Color.WHITE, Color.BLACK, 3f, 0f)
            OSCURO -> barra.background = rectangulo(context, Color.BLACK, AMARILLO, 3f, 0f)
            SUAVE -> barra.background =
                rectangulo(context, SUAVE_BARRA, SUAVE_BARRA_BORDE, 2f, 0f)
            else -> barra.setBackgroundColor(Color.parseColor("#E8F5E9"))
        }
    }

    // En los temas oscuros, el dibujo va sobre un cuadrado blanco: los pictogramas tienen
    // trazos oscuros y sobre fondo oscuro no se verían.
    fun estilizarImagen(context: Context, imagen: ImageView) {
        val m = modo(context)
        if (m == OSCURO || m == SUAVE) {
            imagen.background = rectangulo(context, Color.WHITE, Color.WHITE, 0f, 12f)
            val relleno = dp(context, 3f)
            imagen.setPadding(relleno, relleno, relleno, relleno)
        } else {
            imagen.background = null
            imagen.setPadding(0, 0, 0, 0)
        }
    }

    // Color de la estrella de favorito
    fun colorEstrella(context: Context): Int = when (modo(context)) {
        CLARO -> Color.BLACK
        OSCURO -> AMARILLO
        SUAVE -> SUAVE_ESTRELLA
        else -> Color.parseColor("#FFB300")
    }
}