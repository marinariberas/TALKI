package com.example.talki

import android.annotation.SuppressLint
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.RecyclerView

// Muestra la frase como una fila de pictogramas (lee la lista Frase.items).
// Los números seguidos (Uno + Tres) se juntan en una sola casilla con las cifras ("13").
class FraseAdapter : RecyclerView.Adapter<FraseAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imagen: ImageView = view.findViewById(R.id.imgFrase)
        val texto: TextView = view.findViewById(R.id.txtItemFrase)
        // Tamaño de letra normal, para restaurarlo cuando la casilla se reutiliza
        val tamanoNormal: Float = texto.textSize
    }

    // Dígito que aporta cada pictograma de número (por el nombre de su imagen)
    private val digitos = mapOf(
        "cero" to "0", "uno" to "1", "dos" to "2", "tres" to "3", "cuatro" to "4",
        "cinco" to "5", "seis" to "6", "siete" to "7", "ocho" to "8", "nueve" to "9",
        "diez" to "10"
    )

    // Cada casilla es un grupo de posiciones de Frase.items: uno solo, o varios números seguidos
    private var grupos: List<IntRange> = emptyList()

    init {
        calcularGrupos()
    }

    private fun calcularGrupos() {
        val lista = mutableListOf<IntRange>()
        val items = Frase.items
        var i = 0
        while (i < items.size) {
            var fin = i
            if (digitos.containsKey(items[i].imagen)) {
                while (fin + 1 < items.size && digitos.containsKey(items[fin + 1].imagen)) {
                    fin++
                }
            }
            lista.add(i..fin)
            i = fin + 1
        }
        grupos = lista
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_frase, parent, false)
        return ViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val grupo = grupos[position]
        val contexto = holder.itemView.context
        val texto = holder.texto

        if (grupo.last > grupo.first) {
            // Varios números seguidos: una casilla con las cifras juntas,
            // que se encogen solas si son muchas para que quepan
            val numero = grupo.joinToString("") { digitos.getValue(Frase.items[it].imagen) }
            holder.imagen.visibility = View.GONE
            texto.layoutParams = texto.layoutParams.apply {
                height = ViewGroup.LayoutParams.MATCH_PARENT
            }
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                texto, 12, 36, 1, TypedValue.COMPLEX_UNIT_SP
            )
            texto.text = numero
            Tema.estilizarTarjeta(contexto, holder.itemView, null, 2f)
        } else {
            // Un pictograma normal
            val pictograma = Frase.items[grupo.first]
            holder.imagen.visibility = View.VISIBLE
            TextViewCompat.setAutoSizeTextTypeWithDefaults(
                texto, TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE
            )
            texto.layoutParams = texto.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            texto.setTextSize(TypedValue.COMPLEX_UNIT_PX, holder.tamanoNormal)
            texto.text = pictograma.nombre

            Imagenes.poner(contexto, holder.imagen, pictograma.imagen)

            // Colores según el tema (en el normal, la tarjeta blanca de siempre)
            Tema.estilizarTarjeta(contexto, holder.itemView, null, 2f)
            Tema.estilizarImagen(contexto, holder.imagen)
        }
    }

    override fun getItemCount(): Int = grupos.size

    @SuppressLint("NotifyDataSetChanged")
    fun refrescar() {
        calcularGrupos()
        notifyDataSetChanged()
    }
}