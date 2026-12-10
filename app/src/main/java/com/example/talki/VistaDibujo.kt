package com.example.talki

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

// Zona de dibujo: se dibuja con el dedo sobre fondo blanco.
class VistaDibujo(context: Context, atributos: AttributeSet? = null) : View(context, atributos) {

    // Cada trazo guarda su camino y la pintura (color y grosor) con la que se hizo
    private class Trazo(val camino: Path, val pintura: Paint)

    private val trazos = mutableListOf<Trazo>()
    private var actual: Trazo? = null
    private var ultimoX = 0f
    private var ultimoY = 0f

    private val densidad = resources.displayMetrics.density

    // La zona de dibujo es un cuadrado de, como máximo, 320 dp de lado
    private val ladoMaximo = (320 * densidad).toInt()

    var color: Int = Color.BLACK
    var grosor: Float = 10 * densidad
    var borrando: Boolean = false

    override fun onMeasure(anchoSpec: Int, altoSpec: Int) {
        val ancho = MeasureSpec.getSize(anchoSpec)
        val lado = if (ancho > 0) minOf(ancho, ladoMaximo) else ladoMaximo
        setMeasuredDimension(lado, lado)
    }

    private fun nuevaPintura(): Paint {
        val pintura = Paint(Paint.ANTI_ALIAS_FLAG)
        pintura.style = Paint.Style.STROKE
        pintura.strokeCap = Paint.Cap.ROUND
        pintura.strokeJoin = Paint.Join.ROUND
        pintura.strokeWidth = grosor
        // La goma pinta de blanco, que es el color del fondo
        pintura.color = if (borrando) Color.WHITE else color
        return pintura
    }

    override fun onTouchEvent(evento: MotionEvent): Boolean {
        val x = evento.x
        val y = evento.y

        when (evento.action) {
            MotionEvent.ACTION_DOWN -> {
                // Evita que el desplazamiento de la pantalla se coma el gesto
                parent?.requestDisallowInterceptTouchEvent(true)

                val camino = Path()
                camino.moveTo(x, y)
                camino.lineTo(x + 0.1f, y) // un toque suelto dibuja un punto
                val trazo = Trazo(camino, nuevaPintura())
                trazos.add(trazo)
                actual = trazo
                ultimoX = x
                ultimoY = y
            }
            MotionEvent.ACTION_MOVE -> {
                // Se suaviza el trazo uniendo los puntos con curvas
                actual?.camino?.quadTo(ultimoX, ultimoY, (x + ultimoX) / 2, (y + ultimoY) / 2)
                ultimoX = x
                ultimoY = y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                actual?.camino?.lineTo(x, y)
                parent?.requestDisallowInterceptTouchEvent(false)
                actual = null
            }
            else -> return false
        }
        invalidate()
        return true
    }

    override fun onDraw(lienzo: Canvas) {
        super.onDraw(lienzo)
        lienzo.drawColor(Color.WHITE)
        for (trazo in trazos) {
            lienzo.drawPath(trazo.camino, trazo.pintura)
        }
    }

    fun deshacer() {
        if (trazos.isNotEmpty()) {
            trazos.removeAt(trazos.size - 1)
            invalidate()
        }
    }

    fun borrarTodo() {
        trazos.clear()
        actual = null
        invalidate()
    }

    fun estaVacio(): Boolean = trazos.isEmpty()

    // Devuelve el dibujo como una imagen cuadrada de 400x400 con fondo blanco
    fun exportar(): Bitmap {
        val tam = 400
        val imagen = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(imagen)
        lienzo.drawColor(Color.WHITE)
        if (width > 0) {
            val escala = tam.toFloat() / width
            lienzo.scale(escala, escala)
        }
        for (trazo in trazos) {
            lienzo.drawPath(trazo.camino, trazo.pintura)
        }
        return imagen
    }
}