package com.example.talki

import android.content.Context

// Frases que se completan con los datos del perfil (nombre y contactos de emergencia).
// Salen en la lista de Frases, siempre arriba, y no se pueden borrar.
object FrasesPersonales {

    // Los ids por debajo de este valor son frases personales
    const val LIMITE_ID = -1000L

    private fun cifras(telefono: String): String =
        telefono.filter { it.isDigit() }.toCharArray().joinToString(" ")

    private fun frase(id: Long, texto: String, imagen: String): FraseGuardada {
        val pictograma = Pictograma(0, texto, "Frases", imagen)
        return FraseGuardada(id, listOf(pictograma))
    }

    fun lista(context: Context): List<FraseGuardada> {
        val resultado = mutableListOf<FraseGuardada>()

        // Me llamo...
        val nombre = Emergencia.nombre(context)
        if (nombre.isNotBlank()) {
            resultado.add(frase(-1001L, context.getString(R.string.pers_me_llamo, nombre), "yo"))
        }

        // En caso de emergencia, llamar a... (un contacto por frase)
        val contactos = Emergencia.contactos(context)
        for ((i, contacto) in contactos.withIndex()) {
            val quien = if (contacto.nombre.isBlank()) {
                context.getString(R.string.emerg_contacto_sin_nombre)
            } else {
                contacto.nombre
            }
            val texto = context.getString(R.string.pers_emergencia, quien, cifras(contacto.telefono))
            resultado.add(frase(-1002L - i, texto, "ayuda"))
        }
        return resultado
    }
}