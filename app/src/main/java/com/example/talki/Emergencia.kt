package com.example.talki

import android.content.Context

// Datos de emergencia del perfil actual: nombre, información importante y hasta dos
// contactos. Son opcionales y se guardan solo en el móvil.
object Emergencia {

    class Contacto(val nombre: String, val telefono: String)

    private const val K_BOTON = "emerg_boton"
    private const val K_NOMBRE = "emerg_nombre"
    private const val K_INFO = "emerg_info"
    private const val K_C1_NOMBRE = "emerg_c1_nombre"
    private const val K_C1_TEL = "emerg_c1_tel"
    private const val K_C2_NOMBRE = "emerg_c2_nombre"
    private const val K_C2_TEL = "emerg_c2_tel"

    private fun texto(context: Context, clave: String): String =
        Perfiles.prefs(context).getString(clave, "") ?: ""

    // ---------- Lectura ----------

    // ¿Se ve el botón de emergencia en la pantalla principal? (por defecto, no)
    fun botonActivo(context: Context): Boolean =
        Perfiles.prefs(context).getBoolean(K_BOTON, false)

    fun nombre(context: Context): String = texto(context, K_NOMBRE)
    fun info(context: Context): String = texto(context, K_INFO)

    fun contacto1(context: Context) = Contacto(texto(context, K_C1_NOMBRE), texto(context, K_C1_TEL))
    fun contacto2(context: Context) = Contacto(texto(context, K_C2_NOMBRE), texto(context, K_C2_TEL))

    // Solo los contactos que tienen teléfono
    fun contactos(context: Context): List<Contacto> =
        listOf(contacto1(context), contacto2(context)).filter { it.telefono.isNotBlank() }

    // ---------- Escritura ----------

    fun guardarBoton(context: Context, activo: Boolean) {
        Perfiles.prefs(context).edit().putBoolean(K_BOTON, activo).apply()
    }

    fun guardar(context: Context, nombre: String, info: String, c1: Contacto, c2: Contacto) {
        Perfiles.prefs(context).edit()
            .putString(K_NOMBRE, nombre.trim())
            .putString(K_INFO, info.trim())
            .putString(K_C1_NOMBRE, c1.nombre.trim())
            .putString(K_C1_TEL, c1.telefono.trim())
            .putString(K_C2_NOMBRE, c2.nombre.trim())
            .putString(K_C2_TEL, c2.telefono.trim())
            .apply()
    }

    // ---------- Teléfonos ----------

    // Para marcar: solo cifras y el + del principio
    fun numeroParaMarcar(telefono: String): String =
        telefono.filter { it.isDigit() || it == '+' }

    fun tieneCifrasSuficientes(telefono: String): Boolean =
        telefono.count { it.isDigit() } >= 3

    // Para que la voz lo diga despacio: cifra a cifra
    private fun cifras(telefono: String): String =
        telefono.filter { it.isDigit() }.toCharArray().joinToString(" ")

    // ---------- Textos ----------

    // Lo que dice la voz. Con los datos vacíos queda un mensaje sencillo de ayuda.
    fun mensaje(context: Context): String {
        val partes = mutableListOf(context.getString(R.string.emerg_msg_base))

        val nombre = nombre(context)
        if (nombre.isNotBlank()) partes.add(context.getString(R.string.emerg_msg_nombre, nombre))

        val info = info(context).trim().trimEnd('.')
        if (info.isNotBlank()) partes.add(context.getString(R.string.emerg_msg_info, info))

        for (contacto in contactos(context)) {
            val quien = if (contacto.nombre.isBlank()) {
                context.getString(R.string.emerg_contacto_sin_nombre)
            } else {
                contacto.nombre
            }
            partes.add(context.getString(R.string.emerg_msg_contacto, quien, cifras(contacto.telefono)))
        }
        return partes.joinToString(" ")
    }

    // Lo que se enseña en la pantalla, para quien ayude
    fun tarjeta(context: Context): String {
        val bloques = mutableListOf<String>()

        val nombre = nombre(context)
        if (nombre.isNotBlank()) bloques.add(nombre)

        bloques.add(context.getString(R.string.emerg_tarjeta_aviso))

        val info = info(context)
        if (info.isNotBlank()) bloques.add(info)

        val contactos = contactos(context)
        if (contactos.isNotEmpty()) {
            val lineas = contactos.joinToString("\n") { contacto ->
                if (contacto.nombre.isBlank()) contacto.telefono else "${contacto.nombre}: ${contacto.telefono}"
            }
            bloques.add(context.getString(R.string.emerg_tarjeta_contactos) + "\n" + lineas)
        }
        return bloques.joinToString("\n\n")
    }
}