package com.example.talki

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File

// La frase se guarda aquí para que no se pierda al cambiar de pantalla.
object Frase {
    val items = mutableListOf<Pictograma>()
    fun texto(): String = items.joinToString(" ") { it.nombre }
}

// Un trozo de lo que hay que decir: un texto (con la voz del móvil) o una grabación.
private sealed class Segmento {
    class Texto(val texto: String) : Segmento()
    class Audio(val archivo: File) : Segmento()
}

// Se encarga de la barra de arriba (frase en pictogramas + botones) y de la voz.
class BarraFrase(private val activity: AppCompatActivity) : TextToSpeech.OnInitListener {

    private companion object {
        const val TAG = "TALKI"
    }

    // Estado de la voz (se declara antes del motor, que avisa cuando está listo)
    private var motorListo = false
    private var vozDisponible = false
    private var ultimoAviso = 0L

    // Reproducción por trozos: cada vez que se empieza algo nuevo, "generacion" sube
    // y los avisos pendientes de lo anterior se ignoran.
    private var generacion = 0
    private var segmentos: List<Segmento> = emptyList()
    private var indice = 0
    private var reproductor: MediaPlayer? = null

    private val textToSpeech = TextToSpeech(activity, this)
    private val txtFrase: TextView = activity.findViewById(R.id.txtFrase)
    private val rvFrase: RecyclerView = activity.findViewById(R.id.rvFrase)
    private val adaptador = FraseAdapter()

    // Botón de compartir: solo se ve si el cuidador lo ha activado
    private val btnCompartir: Button? = activity.findViewById(R.id.btnCompartir)

    init {
        rvFrase.layoutManager =
            LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false)
        rvFrase.adapter = adaptador

        activity.findViewById<Button>(R.id.btnHablar).setOnClickListener {
            decirFraseEntera()
        }
        activity.findViewById<Button>(R.id.btnBorrar).setOnClickListener {
            // Si se toca demasiado pronto tras otra pulsación, se ignora
            if (!AjustesAcceso.aceptarToque(activity)) return@setOnClickListener
            if (Frase.items.isNotEmpty()) {
                Frase.items.removeAt(Frase.items.size - 1) // quita el último pictograma
                actualizar()
            }
        }
        btnCompartir?.setOnClickListener { compartirFrase() }
        actualizar()
    }

    // Añade el pictograma a la frase y dice su palabra (conjugada si hace falta)
    fun anadir(pictograma: Pictograma) {
        // Si se toca demasiado pronto tras otra pulsación, se ignora
        if (!AjustesAcceso.aceptarToque(activity)) return

        Estadisticas.registrarPictograma(activity, pictograma.imagen)
        AjustesAcceso.vibrar(activity, activity.window.decorView)
        // Si la opción está activada, el pictograma se ve ampliado un momento
        Ampliado.mostrar(activity, pictograma)
        Frase.items.add(pictograma)
        actualizar()

        // Solo se dice la palabra nueva, con la forma que le toque según lo anterior
        val formas = Gramatica.formas(activity, Frase.items)
        val solo = listOf(pictograma)
        decirItems(solo, Preguntas.limpiar(activity, solo, listOf(formas.last())))
    }

    // Sustituye la frase de la barra por una guardada y la dice entera
    fun usarFrase(items: List<Pictograma>) {
        if (!AjustesAcceso.aceptarToque(activity)) return

        AjustesAcceso.vibrar(activity, activity.window.decorView)
        Frase.items.clear()
        Frase.items.addAll(items)
        actualizar()
        decirFraseEntera()
    }

    // Dice la frase de la barra, con los verbos conjugados y la entonación de pregunta
    private fun decirFraseEntera() {
        if (Frase.items.isEmpty()) return
        Estadisticas.registrarFrase(activity)
        val items = Frase.items.toList()
        val formas = Preguntas.limpiar(activity, items, Gramatica.formas(activity, items))
        decirItems(items, formas)
    }

    // Envía la frase como texto (con los verbos conjugados, igual que suena).
    // No cuenta en las estadísticas y solo manda el texto, nunca fotos ni grabaciones.
    private fun compartirFrase() {
        if (!AjustesAcceso.aceptarToque(activity)) return
        if (Frase.items.isEmpty()) {
            Toast.makeText(activity, R.string.frase_primero, Toast.LENGTH_SHORT).show()
            return
        }
        val items = Frase.items.toList()
        val formas = Preguntas.limpiar(activity, items, Gramatica.formas(activity, items))
        var texto = formas.filter { it.isNotBlank() }.joinToString(" ")
        if (Preguntas.esPregunta(activity, items)) {
            texto = texto.trimEnd(' ', '.', ',', '?') + "?"
        }
        Compartir.enviar(activity, texto)
    }

    // Redibuja la frase: fila de pictogramas, o el texto de ayuda si está vacía
    fun actualizar() {
        adaptador.refrescar()
        val vacia = Frase.items.isEmpty()
        txtFrase.visibility = if (vacia) View.VISIBLE else View.GONE
        rvFrase.visibility = if (vacia) View.GONE else View.VISIBLE
        if (!vacia) rvFrase.scrollToPosition(Frase.items.size - 1)

        // El botón de compartir solo se ve si el cuidador lo ha permitido
        btnCompartir?.visibility = if (Compartir.activo(activity)) View.VISIBLE else View.GONE
    }

    // Muestra un aviso, como máximo uno cada 5 segundos, para no agobiar
    private fun avisar(mensaje: String) {
        val ahora = System.currentTimeMillis()
        if (ahora - ultimoAviso > 5000) {
            ultimoAviso = ahora
            Toast.makeText(activity, mensaje, Toast.LENGTH_LONG).show()
        }
    }

    // ---------- Decir una frase: grabaciones y voz del móvil, por orden ----------

    // Divide la frase en trozos. "formas" es lo que debe decir la voz para cada
    // pictograma. Las palabras con grabación van solas (solo si la forma no ha
    // cambiado) y las palabras seguidas sin grabar se juntan en un único texto.
    // Si es una pregunta, el último trozo de voz termina en "?" para la entonación.
    private fun construirSegmentos(
        items: List<Pictograma>,
        formas: List<String>,
        pregunta: Boolean
    ): List<Segmento> {
        val lista = mutableListOf<Segmento>()
        val pendientes = mutableListOf<String>()

        for (i in items.indices) {
            val pictograma = items[i]
            val forma = formas.getOrElse(i) { pictograma.nombre }
            if (forma.isBlank()) continue   // palabra ya incluida en otra: no se dice

            // La grabación solo vale si la palabra se dice igual que se grabó
            // (sin contar los signos de pregunta)
            val igual = forma.equals(pictograma.nombre, ignoreCase = true) ||
                    Preguntas.sinSignos(forma).equals(Preguntas.sinSignos(pictograma.nombre), ignoreCase = true)
            val grabacion = if (igual) {
                GrabacionesVoz.archivoSiExiste(activity, pictograma.imagen)
            } else {
                null
            }

            if (grabacion != null) {
                if (pendientes.isNotEmpty()) {
                    lista.add(Segmento.Texto(pendientes.joinToString(" ")))
                    pendientes.clear()
                }
                lista.add(Segmento.Audio(grabacion))
            } else {
                pendientes.add(forma)
            }
        }
        if (pendientes.isNotEmpty()) {
            lista.add(Segmento.Texto(pendientes.joinToString(" ")))
        }

        // Entonación de pregunta: el "?" va al final del último trozo de voz del móvil
        // (si la última palabra es una grabación, no se puede cambiar su entonación)
        if (pregunta && lista.isNotEmpty()) {
            val ultimo = lista.last()
            if (ultimo is Segmento.Texto) {
                lista[lista.lastIndex] = Segmento.Texto(ultimo.texto.trimEnd(' ', '.', ',') + "?")
            }
        }
        return lista
    }

    private fun decirItems(items: List<Pictograma>, formas: List<String>) {
        detener()
        if (items.isEmpty()) return

        val pregunta = Preguntas.esPregunta(activity, items)
        segmentos = construirSegmentos(items, formas, pregunta)
        indice = 0
        siguienteSegmento(generacion)
    }

    // Para lo que esté sonando y anula los avisos pendientes
    private fun detener() {
        generacion++
        try {
            reproductor?.stop()
        } catch (e: Exception) {
            // ya estaba parado
        }
        try {
            reproductor?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error al liberar el reproductor", e)
        }
        reproductor = null
        try {
            textToSpeech.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error al parar la voz", e)
        }
    }

    // Pasa al siguiente trozo. "token" indica a qué frase pertenece: si ya se ha
    // empezado otra cosa, se ignora.
    private fun siguienteSegmento(token: Int) {
        if (token != generacion) return
        if (indice >= segmentos.size) return

        val segmento = segmentos[indice]
        indice++

        when (segmento) {
            is Segmento.Texto -> hablarTexto(segmento.texto, token)
            is Segmento.Audio -> reproducirAudio(segmento.archivo, token)
        }
    }

    // Dice un texto con la voz del móvil. Si no se puede, salta al siguiente trozo.
    private fun hablarTexto(texto: String, token: Int) {
        if (!motorListo) {
            avisar(activity.getString(R.string.voz_preparando))
            siguienteSegmento(token)
            return
        }
        if (!vozDisponible) {
            avisar(activity.getString(R.string.voz_no_idioma))
            siguienteSegmento(token)
            return
        }
        try {
            aplicarAjustes()
            val resultado =
                textToSpeech.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "talki_$token")
            if (resultado == TextToSpeech.ERROR) {
                Log.e(TAG, "El motor de voz ha devuelto un error")
                avisar(activity.getString(R.string.voz_error))
                siguienteSegmento(token)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al hablar", e)
            avisar(activity.getString(R.string.voz_error))
            siguienteSegmento(token)
        }
    }

    // Reproduce una grabación. Al terminar, pasa al siguiente trozo.
    private fun reproducirAudio(archivo: File, token: Int) {
        val jugador = MediaPlayer()
        try {
            jugador.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            jugador.setDataSource(archivo.absolutePath)
            jugador.setOnCompletionListener {
                it.release()
                if (reproductor === it) reproductor = null
                siguienteSegmento(token)
            }
            jugador.setOnErrorListener { mp, _, _ ->
                Log.e(TAG, "Error al reproducir una grabación")
                mp.release()
                if (reproductor === mp) reproductor = null
                siguienteSegmento(token)
                true
            }
            jugador.prepare()
            reproductor = jugador
            jugador.start()
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido reproducir la grabación", e)
            try {
                jugador.release()
            } catch (e2: Exception) {
                // nada que hacer
            }
            avisar(activity.getString(R.string.grabacion_error))
            siguienteSegmento(token)
        }
    }

    // El motor de voz avisa aquí cuando termina de decir un texto
    private fun alTerminarVoz(idEnunciado: String?) {
        val token = idEnunciado?.removePrefix("talki_")?.toIntOrNull() ?: return
        activity.runOnUiThread { siguienteSegmento(token) }
    }

    // Aplica velocidad, tono y voz elegidos por el cuidador (solo afectan a la voz del móvil)
    private fun aplicarAjustes() {
        try {
            textToSpeech.setSpeechRate(AjustesVoz.velocidad(activity))
            textToSpeech.setPitch(AjustesVoz.tono(activity))

            val nombre = AjustesVoz.voz(activity)
            if (nombre.isNotEmpty()) {
                val voz = textToSpeech.voices?.firstOrNull { it.name == nombre }
                if (voz != null) textToSpeech.voice = voz
            } else {
                textToSpeech.language = Idioma.locale(activity)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se han podido aplicar los ajustes de voz", e)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "El motor de voz no se ha podido iniciar (código $status)")
            return
        }
        motorListo = true
        try {
            // La voz usa el idioma elegido en la app
            val resultado = textToSpeech.setLanguage(Idioma.locale(activity))
            vozDisponible = resultado != TextToSpeech.LANG_MISSING_DATA &&
                    resultado != TextToSpeech.LANG_NOT_SUPPORTED
            if (!vozDisponible) Log.w(TAG, "No hay voz para este idioma (resultado $resultado)")

            textToSpeech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    alTerminarVoz(utteranceId)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    alTerminarVoz(utteranceId)
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error al configurar el idioma de la voz", e)
        }
    }

    fun liberar() {
        detener()
        try {
            textToSpeech.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error al cerrar el motor de voz", e)
        }
    }
}