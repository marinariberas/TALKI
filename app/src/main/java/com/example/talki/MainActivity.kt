package com.example.talki

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Normalizer
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var barra: BarraFrase
    private lateinit var etBuscar: EditText
    private lateinit var rvCategorias: RecyclerView
    private lateinit var rvResultados: RecyclerView
    private lateinit var txtSinResultados: TextView
    private lateinit var adaptadorCategorias: CategoriaAdapter
    private lateinit var adaptadorResultados: PictogramaAdapter
    private lateinit var todos: List<Pictograma>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // La primera vez se enseña la bienvenida (y se crea el PIN)
        if (!Inicio.bienvenidaVista(this)) {
            startActivity(Intent(this, BienvenidaActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)
        Pantalla.ajustarBordes(this)

        barra = BarraFrase(this)
        todos = PictogramaRepo.cargarTodos(this)

        // Primero se localizan los elementos del diseño...
        etBuscar = findViewById(R.id.etBuscar)
        rvCategorias = findViewById(R.id.rvCategorias)
        rvResultados = findViewById(R.id.rvResultados)
        txtSinResultados = findViewById(R.id.txtSinResultados)

        // ...y solo después se usan.
        val columnas = Pantalla.columnas(this, 200)

        // ----- Categorías -----
        // "Cosas" es una carpeta que contiene Objetos, Ropa, Colores y Colegio
        val categorias = listOf(
            Categoria("Favoritos", "gustar", "#FFF1B8"),
            Categoria("Frases", "porfavor", "#CDEFE3"),
            Categoria("Personas", "personas", "#FFD9A8"),
            Categoria("Acciones", "jugar", "#C8EBC9"),
            Categoria("Comunicación", "si", "#BBDDF7"),
            Categoria("Palabras", "mucho", "#E4C9EE"),
            Categoria("Alimentos", "comida", "#FFCFC2"),
            Categoria("Emociones", "alegrar", "#F9C6DA"),
            Categoria("Salud", "dolor", "#FFC9CB"),
            Categoria("Saludos", "hola", "#B5ECEF"),
            Categoria("Lugares", "casa", "#D9EBBB"),
            Categoria("Transporte", "autobus", "#B9E3FA"),
            Categoria("Cosas", "ocio", "#DCDCDC")
        )

        adaptadorCategorias = CategoriaAdapter(categorias) { categoriaSeleccionada ->
            when (categoriaSeleccionada.nombre) {
                "Frases" -> {
                    // Las frases guardadas tienen su propia pantalla
                    startActivity(Intent(this, FrasesActivity::class.java))
                }
                "Cosas" -> {
                    // Cosas contiene Objetos, Ropa, Colores y Colegio
                    startActivity(Intent(this, CosasActivity::class.java))
                }
                else -> {
                    val intent = Intent(this, PictogramasActivity::class.java)
                    intent.putExtra("categoria", categoriaSeleccionada.nombre)
                    startActivity(intent)
                }
            }
        }
        rvCategorias.layoutManager = GridLayoutManager(this, columnas)
        rvCategorias.adapter = adaptadorCategorias

        // ----- Resultados de la búsqueda -----
        adaptadorResultados = PictogramaAdapter(
            pictogramas = emptyList(),
            esFavorito = { Favoritos.esFavorito(this, it.imagen) },
            onClick = { pictograma ->
                barra.anadir(pictograma)
                etBuscar.setText("")      // vacía la búsqueda y vuelve a las categorías
                etBuscar.clearFocus()
                cerrarTeclado()
            },
            onLongClick = { pictograma ->
                val ahoraEsFavorito = Favoritos.alternar(this, pictograma.imagen)
                val mensaje = if (ahoraEsFavorito) {
                    getString(R.string.favorito_anadido, pictograma.nombre)
                } else {
                    getString(R.string.favorito_quitado, pictograma.nombre)
                }
                Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
                buscar(etBuscar.text.toString())
            }
        )
        rvResultados.layoutManager = GridLayoutManager(this, columnas)
        rvResultados.adapter = adaptadorResultados

        // Cada vez que cambia el texto, se actualiza la búsqueda
        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                buscar(s?.toString() ?: "")
            }
        })

        // La lupa del teclado solo cierra el teclado
        etBuscar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                cerrarTeclado()
                true
            } else {
                false
            }
        }

        findViewById<Button>(R.id.btnCuidador).setOnClickListener { pedirPin() }

        findViewById<View>(R.id.btnEmergencia).apply {
            // Un toque suelto solo avisa; hay que mantener pulsado para entrar
            setOnClickListener {
                Toast.makeText(
                    this@MainActivity, R.string.emergencia_mantener, Toast.LENGTH_SHORT
                ).show()
            }
            setOnLongClickListener {
                startActivity(Intent(this@MainActivity, EmergenciaActivity::class.java))
                true
            }
        }
    }

    // Quita tildes y mayúsculas para comparar: "Mamá" -> "mama"
    private fun normalizar(texto: String): String {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase(Locale.getDefault())
            .trim()
    }

    // Muestra los pictogramas cuyo nombre contiene lo escrito
    private fun buscar(texto: String) {
        val consulta = normalizar(texto)

        if (consulta.isEmpty()) {
            rvResultados.visibility = View.GONE
            txtSinResultados.visibility = View.GONE
            rvCategorias.visibility = View.VISIBLE
            return
        }

        val resultados = todos
            .filter { !Ocultos.estaOculto(this, it.imagen) }
            .filter { normalizar(it.nombre).contains(consulta) }
            // primero los que empiezan por lo escrito
            .sortedBy { if (normalizar(it.nombre).startsWith(consulta)) 0 else 1 }

        adaptadorResultados.actualizar(resultados)

        rvCategorias.visibility = View.GONE
        rvResultados.visibility = if (resultados.isEmpty()) View.GONE else View.VISIBLE
        txtSinResultados.visibility = if (resultados.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun cerrarTeclado() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(etBuscar.windowToken, 0)
    }

    // Ventana que pide el PIN antes de entrar al modo cuidador
    private fun pedirPin() {
        val campo = EditText(this)
        campo.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        campo.hint = getString(R.string.pin_hint)

        AlertDialog.Builder(this)
            .setTitle(R.string.pin_titulo)
            .setMessage(R.string.pin_mensaje)
            .setView(campo)
            .setPositiveButton(R.string.entrar) { _, _ ->
                if (Pin.esCorrecto(this, campo.text.toString())) {
                    startActivity(Intent(this, CuidadorActivity::class.java))
                } else {
                    Toast.makeText(this, Pin.mensajeFallo(this), Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    // Al volver de otra pantalla: se aplica la opción de pantalla encendida, se ve qué
    // perfil está activo, se recalculan las columnas y el tamaño de las tarjetas (por si
    // se han cambiado en Accesibilidad) y se refrescan la frase y los pictogramas
    override fun onResume() {
        super.onResume()
        if (!::barra.isInitialized) return

        Pantalla.aplicarEncendida(this)

        // Si hay más de un perfil, el botón del Modo cuidador dice cuál está activo
        val botonCuidador = findViewById<Button>(R.id.btnCuidador)
        botonCuidador.text = if (Perfiles.lista(this).size > 1) {
            getString(R.string.modo_cuidador_perfil, Perfiles.perfilActivo(this).nombre)
        } else {
            getString(R.string.modo_cuidador)
        }

        // El botón de emergencia solo se ve si el cuidador lo ha activado
        findViewById<View>(R.id.btnEmergencia).visibility =
            if (Emergencia.botonActivo(this)) View.VISIBLE else View.GONE

        val columnas = Pantalla.columnas(this, 200)
        (rvCategorias.layoutManager as GridLayoutManager).spanCount = columnas
        (rvResultados.layoutManager as GridLayoutManager).spanCount = columnas
        adaptadorCategorias.refrescar()

        barra.actualizar()
        todos = PictogramaRepo.cargarTodos(this)
        buscar(etBuscar.text.toString())
    }

    override fun onDestroy() {
        if (::barra.isInitialized) barra.liberar()
        super.onDestroy()
    }
}