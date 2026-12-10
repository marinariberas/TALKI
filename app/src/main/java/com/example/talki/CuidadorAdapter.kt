package com.example.talki

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CuidadorAdapter(
    private var lista: List<Pictograma>,
    private val estaVisible: (Pictograma) -> Boolean,
    private val onCambio: (Pictograma, Boolean) -> Unit,
    private val onLongClick: (Pictograma) -> Unit,
    private val onGrabar: (Pictograma) -> Unit
) : RecyclerView.Adapter<CuidadorAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imagen: ImageView = view.findViewById(R.id.imgCuidador)
        val nombre: TextView = view.findViewById(R.id.txtNombreCuidador)
        val categoria: TextView = view.findViewById(R.id.txtCategoriaCuidador)
        val check: CheckBox = view.findViewById(R.id.chkVisible)
        val botonVoz: Button = view.findViewById(R.id.btnVoz)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_cuidador, parent, false)
        return ViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val pictograma = lista[position]
        val contexto = holder.itemView.context
        val esPropio = PictogramasPropios.esPropio(pictograma.imagen)

        // Colores de la fila según el tema
        Tema.estilizarFila(contexto, holder.itemView)

        // La categoría se ve en el idioma actual (la clave interna es la de español)
        val nombreCategoria = Idioma.categoria(contexto, pictograma.categoria)

        holder.nombre.text = pictograma.nombre
        holder.categoria.text =
            if (esPropio) contexto.getString(R.string.categoria_propio, nombreCategoria) else nombreCategoria

        Imagenes.poner(contexto, holder.imagen, pictograma.imagen)
        Tema.estilizarImagen(contexto, holder.imagen)

        // Botón de voz: 🎤 si no hay grabación y 🎤✓ si ya la hay
        val hayVoz = GrabacionesVoz.existe(contexto, pictograma.imagen)
        holder.botonVoz.text = if (hayVoz) "🎤✓" else "🎤"
        holder.botonVoz.contentDescription =
            if (hayVoz) {
                contexto.getString(R.string.voz_cambiar_desc, pictograma.nombre)
            } else {
                contexto.getString(R.string.voz_grabar_desc, pictograma.nombre)
            }
        holder.botonVoz.setOnClickListener { onGrabar(pictograma) }

        // Primero quitamos el listener para que al colocar la casilla no se dispare solo
        holder.check.setOnCheckedChangeListener(null)
        holder.check.isChecked = estaVisible(pictograma)
        holder.check.setOnCheckedChangeListener { _, marcado ->
            onCambio(pictograma, marcado)
        }

        // Solo los pictogramas propios se pueden borrar
        holder.itemView.setOnLongClickListener {
            if (esPropio) {
                onLongClick(pictograma)
                true
            } else {
                false
            }
        }
    }

    override fun getItemCount(): Int = lista.size

    @SuppressLint("NotifyDataSetChanged")
    fun refrescar() {
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun actualizar(nuevaLista: List<Pictograma>) {
        lista = nuevaLista
        notifyDataSetChanged()
    }
}