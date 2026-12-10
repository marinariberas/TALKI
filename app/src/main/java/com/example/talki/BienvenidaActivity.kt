package com.example.talki

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class BienvenidaActivity : AppCompatActivity() {

    companion object {
        // Si se abre con este dato a "true", es un repaso de la guía desde el Modo cuidador
        const val EXTRA_REPASO = "repaso"
    }

    // Cada página lleva el emoji y los textos (que cambian con el idioma)
    private class Pagina(
        val emoji: String,
        val titulo: Int,
        val texto: Int,
        val pedirPin: Boolean = false
    )

    private lateinit var paginas: List<Pagina>
    private var actual = 0
    private var repaso = false

    private lateinit var txtEmoji: TextView
    private lateinit var txtTitulo: TextView
    private lateinit var txtTexto: TextView
    private lateinit var txtPagina: TextView
    private lateinit var txtErrorPin: TextView
    private lateinit var zonaPin: View
    private lateinit var etPin: EditText
    private lateinit var etPinRepetir: EditText
    private lateinit var btnAtras: Button
    private lateinit var btnSiguiente: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bienvenida)
        Pantalla.ajustarBordes(this)

        repaso = intent.getBooleanExtra(EXTRA_REPASO, false)

        txtEmoji = findViewById(R.id.txtEmoji)
        txtTitulo = findViewById(R.id.txtTitulo)
        txtTexto = findViewById(R.id.txtTexto)
        txtPagina = findViewById(R.id.txtPagina)
        txtErrorPin = findViewById(R.id.txtErrorPin)
        zonaPin = findViewById(R.id.zonaPin)
        etPin = findViewById(R.id.etPin)
        etPinRepetir = findViewById(R.id.etPinRepetir)
        btnAtras = findViewById(R.id.btnAtras)
        btnSiguiente = findViewById(R.id.btnSiguiente)

        val lista = mutableListOf(
            Pagina("👋", R.string.bienvenida_1_titulo, R.string.bienvenida_1_texto),
            Pagina("⭐", R.string.bienvenida_2_titulo, R.string.bienvenida_2_texto),
            Pagina("🔒", R.string.bienvenida_3_titulo, R.string.bienvenida_3_texto)
        )

        // Solo se pide crear el PIN en el primer uso y si todavía no hay uno elegido
        if (!repaso && !Pin.haElegidoPin(this)) {
            lista.add(
                Pagina("🔑", R.string.bienvenida_4_titulo, R.string.bienvenida_4_texto, pedirPin = true)
            )
        }
        paginas = lista

        actual = savedInstanceState?.getInt("pagina", 0) ?: 0
        if (actual >= paginas.size) actual = 0

        btnAtras.setOnClickListener {
            if (actual > 0) {
                actual--
                mostrar()
            }
        }
        btnSiguiente.setOnClickListener { siguiente() }

        // El botón "atrás" del móvil retrocede una página, o cierra la pantalla en la primera
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (actual > 0) {
                    actual--
                    mostrar()
                } else {
                    finish()
                }
            }
        })

        mostrar()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("pagina", actual)
    }

    // Enseña la página actual
    private fun mostrar() {
        val pagina = paginas[actual]
        txtEmoji.text = pagina.emoji
        txtTitulo.text = getString(pagina.titulo)
        txtTexto.text = getString(pagina.texto)
        txtPagina.text = getString(R.string.bienvenida_pagina, actual + 1, paginas.size)

        zonaPin.visibility = if (pagina.pedirPin) View.VISIBLE else View.GONE
        txtErrorPin.visibility = View.GONE

        btnAtras.visibility = if (actual == 0) View.INVISIBLE else View.VISIBLE
        val ultima = actual == paginas.size - 1
        btnSiguiente.text = getString(
            when {
                !ultima -> R.string.siguiente
                repaso -> R.string.cerrar
                else -> R.string.empezar
            }
        )
    }

    private fun siguiente() {
        val pagina = paginas[actual]

        if (pagina.pedirPin) {
            val pin = etPin.text.toString()
            val repetido = etPinRepetir.text.toString()

            when {
                pin.length != 4 -> mostrarError(getString(R.string.pin_4_numeros))
                Pin.esDebil(pin) -> mostrarError(getString(R.string.pin_debil))
                pin != repetido -> mostrarError(getString(R.string.pin_no_coincide))
                else -> {
                    Pin.cambiar(this, pin)
                    terminar()
                }
            }
            return
        }

        if (actual == paginas.size - 1) {
            terminar()
        } else {
            actual++
            mostrar()
        }
    }

    private fun mostrarError(mensaje: String) {
        txtErrorPin.text = mensaje
        txtErrorPin.visibility = View.VISIBLE
    }

    // En el primer uso, marca la bienvenida como vista y pasa a la pantalla principal.
    // En un repaso, solo vuelve a la pantalla anterior.
    private fun terminar() {
        if (repaso) {
            finish()
            return
        }
        Inicio.marcarBienvenidaVista(this)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}