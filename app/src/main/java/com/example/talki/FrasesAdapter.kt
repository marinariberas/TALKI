package com.example.talki

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

// Muestra las frases guardadas: unas miniaturas y el texto completo.
class FrasesAdapter(
    private var lista: List<FraseGuardada>,
    private val onClick: (FraseGuardada) -> Unit,
    private val onLongClick: (FraseGuardada) -> Unit
) : RecyclerView.Adapter<FrasesAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val miniaturas: LinearLayout = view.findViewById(R.id.contenedorMiniaturas)
        val texto: TextView = view.findViewById(R.id.txtFraseGuardada)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_frase_guardada, parent, false)
        return ViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val frase = lista[position]
        holder.texto.text = frase.texto
        holder.itemView.contentDescription = frase.texto

        val contexto = holder.itemView.context

        // Colores según el tema (en el normal, el verde suave de siempre)
        Tema.estilizarTarjeta(contexto, holder.itemView, Color.parseColor("#E8F5E9"), 3f)

        // Las miniaturas se crean aquí (máximo 3) y, si hay más, se indica con "+N"
        val densidad = contexto.resources.displayMetrics.density
        val tam = (44 * densidad).toInt()
        val margen = (2 * densidad).toInt()

        holder.miniaturas.removeAllViews()
        for (pictograma in frase.items.take(3)) {
            val imagen = ImageView(contexto)
            imagen.layoutParams = LinearLayout.LayoutParams(tam, tam).apply {
                setMargins(margen, 0, margen, 0)
            }
            imagen.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            Imagenes.poner(contexto, imagen, pictograma.imagen)
            Tema.estilizarImagen(contexto, imagen)
            holder.miniaturas.addView(imagen)
        }
        if (frase.items.size > 3) {
            val mas = TextView(contexto)
            mas.text = "+${frase.items.size - 3}"
            mas.textSize = 14f
            mas.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            holder.miniaturas.addView(mas)
        }

        holder.itemView.setOnClickListener { onClick(frase) }
        holder.itemView.setOnLongClickListener {
            onLongClick(frase)
            true
        }
    }

    override fun getItemCount(): Int = lista.size

    @SuppressLint("NotifyDataSetChanged")
    fun actualizar(nuevaLista: List<FraseGuardada>) {
        lista = nuevaLista
        notifyDataSetChanged()
    }
}