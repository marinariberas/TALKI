package com.example.talki

import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

// Pantalla de perfiles: crear, usar, cambiar el nombre y borrar.
class PerfilesActivity : AppCompatActivity() {

    private lateinit var contenedor: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfiles)
        Pantalla.ajustarBordes(this, conTeclado = false)
        Pantalla.aplicarEncendida(this)

        contenedor = findViewById(R.id.contenedorPerfiles)

        findViewById<Button>(R.id.btnVolverPerfiles).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnNuevoPerfil).setOnClickListener {
            if (Perfiles.lista(this).size >= Perfiles.MAXIMO) {
                Toast.makeText(
                    this, getString(R.string.perfil_maximo, Perfiles.MAXIMO), Toast.LENGTH_LONG
                ).show()
            } else {
                pedirNombre(null)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mostrar()
    }

    // Dibuja un botón por cada perfil
    private fun mostrar() {
        contenedor.removeAllViews()
        val activo = Perfiles.activo(this)
        val margen = (8 * resources.displayMetrics.density).toInt()

        for (perfil in Perfiles.lista(this)) {
            val boton = Button(this)
            boton.isAllCaps = false
            boton.text = if (perfil.id == activo) {
                getString(R.string.perfil_activo_marca, perfil.nombre)
            } else {
                perfil.nombre
            }
            boton.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, margen, 0, 0) }
            boton.setOnClickListener { mostrarOpciones(perfil) }
            contenedor.addView(boton)
        }
    }

    private fun mostrarOpciones(perfil: Perfiles.Perfil) {
        val opciones = arrayOf(
            getString(R.string.perfil_opcion_usar),
            getString(R.string.perfil_opcion_renombrar),
            getString(R.string.perfil_opcion_borrar)
        )
        AlertDialog.Builder(this)
            .setTitle(perfil.nombre)
            .setItems(opciones) { _, posicion ->
                when (posicion) {
                    0 -> usar(perfil)
                    1 -> pedirNombre(perfil)
                    2 -> confirmarBorrado(perfil)
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    // Cambia de perfil. La frase de la barra era del perfil anterior, así que se vacía.
    private fun usar(perfil: Perfiles.Perfil) {
        val temaAntes = Tema.modo(this)
        Perfiles.cambiar(this, perfil.id)
        Frase.items.clear()
        Toast.makeText(this, getString(R.string.perfil_cambiado, perfil.nombre), Toast.LENGTH_SHORT).show()

        // Si el perfil nuevo tiene otro tema de colores, esta pantalla se crea de nuevo
        if (Tema.modo(this) != temaAntes) recreate() else mostrar()
    }

    // Ventana para escribir el nombre (de un perfil nuevo o para cambiar el de uno existente)
    private fun pedirNombre(existente: Perfiles.Perfil?) {
        val campo = EditText(this)
        campo.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        campo.filters = arrayOf(InputFilter.LengthFilter(Perfiles.MAX_LETRAS))
        campo.hint = getString(R.string.perfil_nombre_hint)
        if (existente != null) campo.setText(existente.nombre)

        AlertDialog.Builder(this)
            .setTitle(if (existente == null) R.string.perfil_crear_titulo else R.string.perfil_renombrar_titulo)
            .setView(campo)
            .setPositiveButton(R.string.guardar) { _, _ ->
                val nombre = campo.text.toString().trim()
                val repetido = Perfiles.lista(this).any {
                    it.id != existente?.id && it.nombre.equals(nombre, ignoreCase = true)
                }
                when {
                    nombre.isEmpty() ->
                        Toast.makeText(this, R.string.nuevo_falta_nombre, Toast.LENGTH_SHORT).show()
                    repetido ->
                        Toast.makeText(this, R.string.perfil_nombre_repetido, Toast.LENGTH_SHORT).show()
                    existente == null -> {
                        val creado = Perfiles.crear(this, nombre)
                        if (creado != null) {
                            Toast.makeText(
                                this, getString(R.string.perfil_creado, creado.nombre), Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    else -> Perfiles.renombrar(this, existente.id, nombre)
                }
                mostrar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun confirmarBorrado(perfil: Perfiles.Perfil) {
        if (perfil.id == Perfiles.PRINCIPAL) {
            Toast.makeText(this, R.string.perfil_no_borrar_principal, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.perfil_borrar_titulo)
            .setMessage(getString(R.string.perfil_borrar_mensaje, perfil.nombre))
            .setPositiveButton(R.string.borrar) { _, _ ->
                val eraElActivo = Perfiles.activo(this) == perfil.id
                val temaAntes = Tema.modo(this)
                Perfiles.eliminar(this, perfil.id)
                if (eraElActivo) Frase.items.clear()
                Toast.makeText(this, R.string.perfil_borrado, Toast.LENGTH_SHORT).show()
                if (Tema.modo(this) != temaAntes) recreate() else mostrar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
}