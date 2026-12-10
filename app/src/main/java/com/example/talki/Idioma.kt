package com.example.talki

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

// Idioma de la app: "es" (español, el de por defecto) o "en" (inglés).
object Idioma {

    val DISPONIBLES = listOf("es", "en")

    // Idioma que se está usando: el elegido en la app o, si no hay ninguno,
    // el del móvil. Si no es uno de los disponibles, se usa español.
    fun codigo(context: Context): String {
        val elegidos = AppCompatDelegate.getApplicationLocales()
        val lengua = if (!elegidos.isEmpty) {
            elegidos[0]?.language
        } else {
            context.resources.configuration.locales[0].language
        }
        return if (lengua != null && lengua in DISPONIBLES) lengua else "es"
    }

    // El "locale" que debe usar la voz de síntesis
    fun locale(context: Context): Locale = when (codigo(context)) {
        "en" -> Locale.ENGLISH
        else -> Locale("es", "ES")
    }

    // Cambia el idioma de la app. Android vuelve a crear las pantallas abiertas.
    fun cambiar(codigo: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(codigo))
    }

    // Nombre visible de una categoría. La clave interna es siempre el nombre en español.
    fun categoria(context: Context, clave: String): String {
        val recurso = when (clave) {
            "Favoritos" -> R.string.cat_favoritos
            "Frases" -> R.string.cat_frases
            "Personas" -> R.string.cat_personas
            "Acciones" -> R.string.cat_acciones
            "Comunicación" -> R.string.cat_comunicacion
            "Palabras" -> R.string.cat_palabras
            "Alimentos" -> R.string.cat_alimentos
            "Emociones" -> R.string.cat_emociones
            "Salud" -> R.string.cat_salud
            "Saludos" -> R.string.cat_saludos
            "Lugares" -> R.string.cat_lugares
            "Transporte" -> R.string.cat_transporte
            "Objetos" -> R.string.cat_objetos
            "Ropa" -> R.string.cat_ropa
            "Colegio" -> R.string.cat_colegio
            "Colores" -> R.string.cat_colores
            "Cosas" -> R.string.cat_cosas
            "Otros" -> R.string.cat_otros
            "Números" -> R.string.cat_numeros

            else -> return clave
        }
        return context.getString(recurso)
    }
}