package com.example.talki

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CategoriaAdapter(
    private val categorias: List<Categoria>,
    private val onClick: (Categoria) -> Unit
) : RecyclerView.Adapter<CategoriaAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imagen: ImageView = view.findViewById(R.id.imgCategoria)
        val texto: TextView = view.findViewById(R.id.txtCategoria)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_categoria, parent, false)
        return ViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val categoria = categorias[position]
        val contexto = holder.itemView.context

        // El nombre que se ve depende del idioma; la clave interna sigue siendo la misma
        holder.texto.text = Idioma.categoria(contexto, categoria.nombre)

        // Color de la tarjeta: el de su categoría o el del tema de alto contraste
        Tema.estilizarTarjeta(contexto, holder.itemView, Color.parseColor(categoria.color))

        val idImagen = contexto.resources.getIdentifier(categoria.icono, "drawable", contexto.packageName)
        if (idImagen != 0) {
            holder.imagen.setImageResource(idImagen)
        }
        Tema.estilizarImagen(contexto, holder.imagen)

        // Tamaño de la tarjeta y de la letra elegidos en Accesibilidad
        Tamanos.aplicar(contexto, holder.itemView, holder.imagen, holder.texto)

        holder.itemView.setOnClickListener { onClick(categoria) }
    }

    override fun getItemCount(): Int = categorias.size

    // Vuelve a dibujar las tarjetas (por ejemplo, tras cambiar su tamaño)
    @SuppressLint("NotifyDataSetChanged")
    fun refrescar() {
        notifyDataSetChanged()
    }
}