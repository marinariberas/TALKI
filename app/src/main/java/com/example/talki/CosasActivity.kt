package com.example.talki

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

// Carpeta "Cosas": dentro están Objetos, Ropa, Colores, Colegio y Números
class CosasActivity : AppCompatActivity() {

    private lateinit var adaptador: CategoriaAdapter
    private lateinit var rvCosas: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cosas)
        Pantalla.ajustarBordes(this, conTeclado = false)

        findViewById<Button>(R.id.btnVolverCosas).setOnClickListener { finish() }

        val carpetas = listOf(
            Categoria("Objetos", "juguete", "#FFE08A"),
            Categoria("Ropa", "camiseta", "#D6D1F5"),
            Categoria("Colores", "colores", "#F7D6EC"),
            Categoria("Colegio", "lapiz", "#EAD7B7"),
            Categoria("Números", "numeros", "#C5E1F5")
        )

        adaptador = CategoriaAdapter(carpetas) { carpeta ->
            val intent = Intent(this, PictogramasActivity::class.java)
            intent.putExtra("categoria", carpeta.nombre)
            startActivity(intent)
        }

        rvCosas = findViewById(R.id.rvCosas)
        rvCosas.layoutManager = GridLayoutManager(this, Pantalla.columnas(this, 200))
        rvCosas.adapter = adaptador
    }

    // Al volver: se recalculan las columnas y el tamaño de las tarjetas
    override fun onResume() {
        super.onResume()
        if (!::adaptador.isInitialized) return
        (rvCosas.layoutManager as GridLayoutManager).spanCount = Pantalla.columnas(this, 200)
        adaptador.refrescar()
    }
}