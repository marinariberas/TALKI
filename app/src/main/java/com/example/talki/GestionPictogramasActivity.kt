package com.example.talki

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

// Lista de todos los pictogramas: ocultar o mostrar, grabar su voz y borrar los propios.
class GestionPictogramasActivity : AppCompatActivity() {

    private lateinit var adaptador: CuidadorAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gestion_pictogramas)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        findViewById<Button>(R.id.btnVolverGestion).setOnClickListener { finish() }

        adaptador = CuidadorAdapter(
            lista = PictogramaRepo.cargarTodos(this),
            estaVisible = { !Ocultos.estaOculto(this, it.imagen) },
            onCambio = { pictograma, visible ->
                Ocultos.ocultar(this, pictograma.imagen, !visible)
            },
            onLongClick = { pictograma -> confirmarBorrado(pictograma) },
            onGrabar = { pictograma -> abrirGrabacion(pictograma) }
        )

        val recyclerView = findViewById<RecyclerView>(R.id.rvCuidador)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adaptador

        findViewById<Button>(R.id.btnMostrarTodos).setOnClickListener {
            Ocultos.restablecer(this)
            adaptador.refrescar()
            Toast.makeText(this, R.string.cuidador_todos_visibles, Toast.LENGTH_SHORT).show()
        }
    }

    // Al volver de grabar una voz o de crear un pictograma, se recarga la lista
    override fun onResume() {
        super.onResume()
        adaptador.actualizar(PictogramaRepo.cargarTodos(this))
    }

    // Abre la pantalla para grabar la voz de un pictograma
    private fun abrirGrabacion(pictograma: Pictograma) {
        val intent = Intent(this, GrabarVozActivity::class.java)
        intent.putExtra(GrabarVozActivity.EXTRA_IMAGEN, pictograma.imagen)
        intent.putExtra(GrabarVozActivity.EXTRA_NOMBRE, pictograma.nombre)
        startActivity(intent)
    }

    private fun confirmarBorrado(pictograma: Pictograma) {
        AlertDialog.Builder(this)
            .setTitle(R.string.cuidador_borrar_titulo)
            .setMessage(getString(R.string.cuidador_borrar_mensaje, pictograma.nombre))
            .setPositiveButton(R.string.borrar) { _, _ ->
                PictogramasPropios.eliminar(this, pictograma.imagen)
                // Se borran las grabaciones de todos los idiomas
                GrabacionesVoz.eliminarTodas(this, pictograma.imagen)
                adaptador.actualizar(PictogramaRepo.cargarTodos(this))
                Toast.makeText(this, R.string.cuidador_borrado, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
}