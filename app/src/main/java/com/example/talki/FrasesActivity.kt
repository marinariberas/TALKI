package com.example.talki

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class FrasesActivity : AppCompatActivity() {

    private lateinit var barra: BarraFrase
    private lateinit var adaptador: FrasesAdapter
    private lateinit var txtSinFrases: TextView

    // Primero las frases personales (nombre, emergencia) y luego las de siempre
    private fun todas(): List<FraseGuardada> =
        FrasesPersonales.lista(this) + FrasesGuardadas.listar(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_frases)
        Pantalla.ajustarBordes(this)
        Pantalla.aplicarEncendida(this)

        barra = BarraFrase(this)
        txtSinFrases = findViewById(R.id.txtSinFrases)

        findViewById<Button>(R.id.btnVolverFrases).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnGuardarFrase).setOnClickListener { guardarFraseActual() }

        adaptador = FrasesAdapter(
            lista = todas(),
            onClick = { frase -> barra.usarFrase(frase.items) },
            onLongClick = { frase -> confirmarBorrado(frase) }
        )

        val recyclerView = findViewById<RecyclerView>(R.id.rvFrases)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adaptador

        refrescar()
    }

    // Por si el cuidador cambia los datos de emergencia y vuelve a esta pantalla
    override fun onResume() {
        super.onResume()
        refrescar()
    }

    private fun refrescar() {
        val lista = todas()
        adaptador.actualizar(lista)
        txtSinFrases.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
    }

    // Guarda la frase que hay ahora mismo en la barra de arriba
    private fun guardarFraseActual() {
        if (Frase.items.isEmpty()) {
            Toast.makeText(
                this,
                "Primero construye una frase con los pictogramas",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val mensaje = when (FrasesGuardadas.agregar(this, Frase.items.toList())) {
            ResultadoGuardado.GUARDADA -> "Frase guardada"
            ResultadoGuardado.REPETIDA -> "Esa frase ya está guardada"
            ResultadoGuardado.LLENA ->
                "Ya hay ${FrasesGuardadas.MAXIMO} frases. Borra alguna para guardar otra"
            ResultadoGuardado.ERROR -> "No se ha podido guardar la frase"
        }
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
        refrescar()
    }

    private fun confirmarBorrado(frase: FraseGuardada) {
        // Las frases personales salen de los datos de emergencia
        if (frase.id <= FrasesPersonales.LIMITE_ID) {
            Toast.makeText(this, R.string.pers_no_borrar, Toast.LENGTH_LONG).show()
            return
        }

        // Las frases que vienen con la app no se pueden borrar
        if (frase.esBase) {
            Toast.makeText(
                this,
                "Esta frase viene con la aplicación y no se puede borrar",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Borrar frase")
            .setMessage("¿Borrar \"${frase.texto}\"?")
            .setPositiveButton("Borrar") { _, _ ->
                FrasesGuardadas.eliminar(this, frase.id)
                refrescar()
                Toast.makeText(this, "Frase borrada", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onDestroy() {
        barra.liberar()
        super.onDestroy()
    }
}