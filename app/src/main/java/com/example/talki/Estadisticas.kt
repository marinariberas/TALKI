package com.example.talki

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

// Estadísticas de uso de cada perfil: cuántos pictogramas se pulsan y cuántas frases se dicen,
// por día, durante los últimos 90 días. Solo se guardan contadores, nunca el texto de las frases.
// El archivo está en la carpeta del perfil, así que la copia de seguridad también lo incluye.
object Estadisticas {

    private const val TAG = "TALKI"
    private const val ARCHIVO = "estadisticas.json"
    private const val K_ACTIVAS = "estadisticas_activas"
    private const val DIAS_GUARDADOS = 90

    // Las escrituras se hacen una a una y fuera del hilo principal, para no frenar la pantalla
    private val cerrojo = Any()
    private val hilo = Executors.newSingleThreadExecutor()

    class Dia(val fecha: String, val pictogramas: Int, val frases: Int)
    class Uso(val imagen: String, val veces: Int)
    class Resumen(
        val frasesHoy: Int,
        val frasesSemana: Int,
        val frasesTotal: Int,
        val pictogramasTotal: Int,
        val ultimosDias: List<Dia>,
        val masUsados: List<Uso>
    )

    private fun archivo(context: Context) = File(Perfiles.carpeta(context), ARCHIVO)

    // Fecha de hace N días en formato 2026-12-18 (se ordena bien como texto)
    private fun fechaHace(dias: Int): String {
        val calendario = Calendar.getInstance()
        calendario.add(Calendar.DAY_OF_YEAR, -dias)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendario.time)
    }

    // ---------- Activar o desactivar ----------

    fun activas(context: Context): Boolean = Perfiles.prefs(context).getBoolean(K_ACTIVAS, true)

    fun guardarActivas(context: Context, valor: Boolean) {
        Perfiles.prefs(context).edit().putBoolean(K_ACTIVAS, valor).apply()
    }

    // ---------- Registrar ----------

    fun registrarPictograma(context: Context, imagen: String) = registrar(context, imagen)

    fun registrarFrase(context: Context) = registrar(context, null)

    private fun registrar(context: Context, imagen: String?) {
        if (!activas(context)) return
        // El perfil y la fecha se miran ahora, no cuando termine la escritura
        val destino = archivo(context)
        val hoy = fechaHace(0)
        val limite = fechaHace(DIAS_GUARDADOS)

        hilo.execute {
            synchronized(cerrojo) {
                try {
                    val datos = leer(destino)
                    val dias = datos.optJSONObject("dias") ?: JSONObject()
                    val dia = dias.optJSONObject(hoy) ?: JSONObject()

                    if (imagen != null) {
                        dia.put("p", dia.optInt("p") + 1)
                        val usos = dia.optJSONObject("u") ?: JSONObject()
                        usos.put(imagen, usos.optInt(imagen) + 1)
                        dia.put("u", usos)
                    } else {
                        dia.put("f", dia.optInt("f") + 1)
                    }
                    dias.put(hoy, dia)

                    // Se quitan los días de hace más de 90
                    val viejos = mutableListOf<String>()
                    for (clave in dias.keys()) if (clave < limite) viejos.add(clave)
                    for (clave in viejos) dias.remove(clave)

                    datos.put("dias", dias)
                    escribir(destino, datos)
                } catch (e: Exception) {
                    Log.w(TAG, "No se han podido guardar las estadísticas", e)
                }
            }
        }
    }

    // ---------- Leer ----------

    fun resumen(context: Context): Resumen {
        val origen = archivo(context)
        val datos = synchronized(cerrojo) { leer(origen) }
        val dias = datos.optJSONObject("dias") ?: JSONObject()

        // Los últimos 7 días, del más antiguo al de hoy
        val ultimos = mutableListOf<Dia>()
        for (i in 6 downTo 0) {
            val fecha = fechaHace(i)
            val d = dias.optJSONObject(fecha)
            ultimos.add(Dia(fecha, d?.optInt("p") ?: 0, d?.optInt("f") ?: 0))
        }

        var frasesTotal = 0
        var pictogramasTotal = 0
        val usos = mutableMapOf<String, Int>()
        for (clave in dias.keys()) {
            val d = dias.optJSONObject(clave) ?: continue
            frasesTotal += d.optInt("f")
            pictogramasTotal += d.optInt("p")
            val u = d.optJSONObject("u") ?: continue
            for (imagen in u.keys()) usos[imagen] = (usos[imagen] ?: 0) + u.optInt(imagen)
        }
        val masUsados = usos.entries
            .sortedByDescending { it.value }
            .take(10)
            .map { Uso(it.key, it.value) }

        return Resumen(
            frasesHoy = ultimos.last().frases,
            frasesSemana = ultimos.sumOf { it.frases },
            frasesTotal = frasesTotal,
            pictogramasTotal = pictogramasTotal,
            ultimosDias = ultimos,
            masUsados = masUsados
        )
    }

    fun borrar(context: Context) {
        val destino = archivo(context)
        synchronized(cerrojo) { destino.delete() }
    }

    // ---------- Archivo ----------

    private fun leer(archivo: File): JSONObject {
        if (!archivo.exists()) return JSONObject()
        return try {
            JSONObject(archivo.readText())
        } catch (e: Exception) {
            Log.w(TAG, "Estadísticas ilegibles, se empieza de cero", e)
            JSONObject()
        }
    }

    // Primero a un archivo temporal y luego se cambia por el definitivo
    private fun escribir(destino: File, datos: JSONObject) {
        val temporal = File(destino.parentFile, "$ARCHIVO.tmp")
        temporal.writeText(datos.toString())
        if (!temporal.renameTo(destino)) {
            destino.writeText(datos.toString())
            temporal.delete()
        }
    }
}