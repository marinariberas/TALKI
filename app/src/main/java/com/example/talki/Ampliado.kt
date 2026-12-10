package com.example.talki

import android.app.Activity
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

// Vista ampliada del pictograma: al pulsarlo se ve grande en el centro de la pantalla
// unos segundos. No recoge toques, así que se puede seguir pulsando por debajo.
object Ampliado {

    private const val K_AMPLIADO = "vista_ampliada"
    private const val DURACION_MS = 2000L
    private const val ETIQUETA = "talki_ampliado"

    private val manejador = Handler(Looper.getMainLooper())
    private var retirada: Runnable? = null

    // ¿Está activada la opción para el perfil actual? (por defecto, no)
    fun activo(activity: Activity): Boolean =
        Perfiles.prefs(activity).getBoolean(K_AMPLIADO, false)

    fun guardar(activity: Activity, valor: Boolean) {
        Perfiles.prefs(activity).edit().putBoolean(K_AMPLIADO, valor).apply()
    }

    fun mostrar(activity: Activity, pictograma: Pictograma) {
        if (!activo(activity)) return

        val raiz = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        quitar(raiz)

        val densidad = activity.resources.displayMetrics.density
        val pantalla = activity.resources.displayMetrics
        val lado = (minOf(pantalla.widthPixels, pantalla.heightPixels) * 0.5f).toInt()
        val relleno = (16 * densidad).toInt()

        // Tarjeta con el mismo aspecto que las demás (y el tema de contraste elegido)
        val tarjeta = LinearLayout(activity)
        tarjeta.orientation = LinearLayout.VERTICAL
        tarjeta.gravity = Gravity.CENTER
        tarjeta.setPadding(relleno, relleno, relleno, relleno)
        Tema.estilizarTarjeta(activity, tarjeta, Color.parseColor("#FFF3E0"))

        val imagen = ImageView(activity)
        imagen.layoutParams = LinearLayout.LayoutParams(lado, lado)
        Imagenes.poner(activity, imagen, pictograma.imagen)
        Tema.estilizarImagen(activity, imagen)
        tarjeta.addView(imagen)

        val texto = TextView(activity)
        texto.text = pictograma.nombre
        texto.textSize = 28f
        texto.gravity = Gravity.CENTER
        texto.setTypeface(texto.typeface, android.graphics.Typeface.BOLD)
        texto.setPadding(0, relleno, 0, 0)
        tarjeta.addView(texto)

        // La capa ocupa toda la pantalla pero no recoge toques ni los lee TalkBack
        val capa = FrameLayout(activity)
        capa.tag = ETIQUETA
        capa.isClickable = false
        capa.isFocusable = false
        capa.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        capa.addView(
            tarjeta,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        raiz.addView(
            capa,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val tarea = Runnable { quitar(raiz) }
        retirada = tarea
        manejador.postDelayed(tarea, DURACION_MS)
    }

    // Quita la vista ampliada que haya y cancela su retirada pendiente
    private fun quitar(raiz: ViewGroup) {
        retirada?.let { manejador.removeCallbacks(it) }
        retirada = null
        raiz.findViewWithTag<View>(ETIQUETA)?.let { raiz.removeView(it) }
    }
}