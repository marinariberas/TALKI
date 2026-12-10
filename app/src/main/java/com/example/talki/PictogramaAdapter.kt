package com.example.talki

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class PictogramaAdapter(
    private var pictogramas: List<Pictograma>,
    private val esFavorito: (Pictograma) -> Boolean,
    private val onClick: (Pictograma) -> Unit,
    private val onLongClick: (Pictograma) -> Unit
) : RecyclerView.Adapter<PictogramaAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tarjeta: View = view.findViewById(R.id.tarjeta)
        val imagen: ImageView = view.findViewById(R.id.imgPictograma)
        val texto: TextView = view.findViewById(R.id.txtPictograma)
        val estrella: TextView = view.findViewById(R.id.txtEstrella)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_pictograma, parent, false)
        return ViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val pictograma = pictogramas[position]
        val contexto = holder.itemView.context
        holder.texto.text = pictograma.nombre

        Imagenes.poner(contexto, holder.imagen, pictograma.imagen)

        // Colores según el tema (en el normal, el color suave de siempre)
        Tema.estilizarTarjeta(contexto, holder.tarjeta, Color.parseColor("#FFF3E0"))
        Tema.estilizarImagen(contexto, holder.imagen)
        holder.estrella.setTextColor(Tema.colorEstrella(contexto))

        // Tamaño de la tarjeta y de la letra elegidos en Accesibilidad
        Tamanos.aplicar(contexto, holder.itemView, holder.imagen, holder.texto)

        // Muestra la estrella solo si es favorito
        holder.estrella.visibility = if (esFavorito(pictograma)) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener { onClick(pictograma) }
        holder.itemView.setOnLongClickListener {
            onLongClick(pictograma)
            true
        }
    }

    override fun getItemCount(): Int = pictogramas.size

    // Cambia la lista mostrada (por ejemplo, tras quitar un favorito)
    @SuppressLint("NotifyDataSetChanged")
    fun actualizar(nuevaLista: List<Pictograma>) {
        pictogramas = nuevaLista
        notifyDataSetChanged()
    }
}