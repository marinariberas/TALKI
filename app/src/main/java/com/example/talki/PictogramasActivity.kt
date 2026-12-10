package com.example.talki

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class PictogramasActivity : AppCompatActivity() {

    private lateinit var barra: BarraFrase
    private lateinit var adaptador: PictogramaAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var txtVacio: TextView
    private var categoria = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pictogramas)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        barra = BarraFrase(this)
        categoria = intent.getStringExtra("categoria") ?: ""
        txtVacio = findViewById(R.id.txtVacio)

        findViewById<Button>(R.id.btnVolver).setOnClickListener { finish() }

        adaptador = PictogramaAdapter(
            pictogramas = cargarLista(),
            esFavorito = { Favoritos.esFavorito(this, it.imagen) },
            onClick = { barra.anadir(it) },
            onLongClick = { pictograma ->
                val ahoraEsFavorito = Favoritos.alternar(this, pictograma.imagen)
                val mensaje = if (ahoraEsFavorito) {
                    getString(R.string.favorito_anadido, pictograma.nombre)
                } else {
                    getString(R.string.favorito_quitado, pictograma.nombre)
                }
                Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
                refrescar()
            }
        )

        recyclerView = findViewById(R.id.rvPictogramas)
        recyclerView.layoutManager = GridLayoutManager(this, Pantalla.columnas(this, 150))
        recyclerView.adapter = adaptador

        refrescar()
    }

    // Si la categoría es "Favoritos" muestra los marcados; si no, los de esa categoría.
    // En los dos casos se quitan los que el cuidador haya ocultado.
    private fun cargarLista(): List<Pictograma> {
        val todos = PictogramaRepo.cargarTodos(this)
            .filter { !Ocultos.estaOculto(this, it.imagen) }
        return if (categoria == "Favoritos") {
            todos.filter { Favoritos.esFavorito(this, it.imagen) }
        } else {
            todos.filter { it.categoria == categoria }
        }
    }

    private fun refrescar() {
        val lista = cargarLista()
        adaptador.actualizar(lista)
        txtVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
    }

    // Al volver de otra pantalla se recalculan las columnas y el tamaño de las tarjetas
    override fun onResume() {
        super.onResume()
        (recyclerView.layoutManager as GridLayoutManager).spanCount = Pantalla.columnas(this, 150)
        refrescar()
    }

    override fun onDestroy() {
        barra.liberar()
        super.onDestroy()
    }
}