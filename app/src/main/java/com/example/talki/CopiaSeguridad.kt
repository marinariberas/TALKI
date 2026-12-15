package com.example.talki

import android.content.Context
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// Copia de seguridad: un archivo .talki (un ZIP) con los perfiles, sus ajustes, frases,
// pictogramas propios y voces grabadas. El PIN, el idioma y los datos comunes NO se copian.
object CopiaSeguridad {

    private const val TAG = "TALKI"
    private const val VERSION = 1
    private const val MANIFIESTO = "manifiesto.json"
    private const val LIMITE_BYTES = 300L * 1024 * 1024

    enum class Modo { SUSTITUIR, ANADIR }

    class Resultado(val ok: Boolean, val perfiles: Int = 0, val omitidos: Int = 0)

    fun nombreSugerido(): String {
        val fecha = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "TALKI_copia_$fecha.talki"
    }

    // Claves que nunca se copian ni se tocan al restaurar
    private fun protegida(clave: String, id: Int): Boolean {
        if (id == Perfiles.PRINCIPAL && clave in Perfiles.CLAVES_COMUNES) return true
        val c = clave.lowercase()
        return c.contains("pin") || c.contains("hash") || c.contains("salt") ||
                c.contains("idioma") || c.contains("pantalla")
    }

    // Archivos de un perfil que entran en la copia
    private fun archivosDe(base: File, id: Int): List<File> =
        base.walkTopDown().filter { f ->
            val rel = f.relativeTo(base).invariantSeparatorsPath
            f.isFile && !f.name.endsWith(".tmp") &&
                    !(id == Perfiles.PRINCIPAL && rel.startsWith("perfil_"))
        }.toList()

    // ---------- Exportar ----------

    fun exportar(context: Context, destino: Uri): Boolean {
        return try {
            val salida = context.contentResolver.openOutputStream(destino) ?: return false
            ZipOutputStream(salida.buffered()).use { zip ->
                val perfiles = Perfiles.lista(context)

                val manifiesto = JSONObject()
                manifiesto.put("app", "TALKI")
                manifiesto.put("version", VERSION)
                val array = JSONArray()
                for (p in perfiles) {
                    array.put(JSONObject().put("id", p.id).put("nombre", p.nombre))
                }
                manifiesto.put("perfiles", array)
                escribir(zip, MANIFIESTO, manifiesto.toString())

                for (p in perfiles) {
                    escribir(zip, "p${p.id}/ajustes.json", ajustesJson(context, p.id).toString())
                    val base = Perfiles.carpetaDe(context, p.id)
                    for (f in archivosDe(base, p.id)) {
                        val rel = f.relativeTo(base).invariantSeparatorsPath
                        zip.putNextEntry(ZipEntry("p${p.id}/archivos/$rel"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido crear la copia de seguridad", e)
            false
        }
    }

    private fun escribir(zip: ZipOutputStream, nombre: String, texto: String) {
        zip.putNextEntry(ZipEntry(nombre))
        zip.write(texto.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun ajustesJson(context: Context, id: Int): JSONArray {
        val array = JSONArray()
        for ((clave, valor) in Perfiles.prefsDe(context, id).all) {
            if (valor == null || protegida(clave, id)) continue
            val obj = JSONObject().put("k", clave)
            when (valor) {
                is Boolean -> obj.put("t", "b").put("v", valor)
                is Int -> obj.put("t", "i").put("v", valor)
                is Long -> obj.put("t", "l").put("v", valor)
                is Float -> obj.put("t", "f").put("v", valor.toDouble())
                is String -> obj.put("t", "s").put("v", valor)
                is Set<*> -> obj.put("t", "c").put("v", JSONArray(valor.map { it.toString() }))
                else -> continue
            }
            array.put(obj)
        }
        return array
    }

    // ---------- Importar ----------

    fun importar(context: Context, origen: Uri, modo: Modo): Resultado {
        val temporal = File(context.cacheDir, "restaurar")
        return try {
            temporal.deleteRecursively()
            temporal.mkdirs()
            val entrada = context.contentResolver.openInputStream(origen)
                ?: return Resultado(false)
            descomprimir(entrada, temporal)

            val archivoManifiesto = File(temporal, MANIFIESTO)
            if (!archivoManifiesto.exists()) return Resultado(false)
            val manifiesto = JSONObject(archivoManifiesto.readText())
            if (manifiesto.optString("app") != "TALKI" ||
                manifiesto.optInt("version", 0) > VERSION
            ) return Resultado(false)

            if (modo == Modo.SUSTITUIR) {
                for (p in Perfiles.lista(context)) {
                    if (p.id != Perfiles.PRINCIPAL) Perfiles.eliminar(context, p.id)
                }
                vaciarPrincipal(context)
            }

            val lista = manifiesto.getJSONArray("perfiles")
            var hechos = 0
            var omitidos = 0
            for (i in 0 until lista.length()) {
                val obj = lista.getJSONObject(i)
                val idViejo = obj.getInt("id")
                val nombre = obj.getString("nombre")

                val idNuevo: Int? =
                    if (modo == Modo.SUSTITUIR && idViejo == Perfiles.PRINCIPAL) {
                        Perfiles.PRINCIPAL
                    } else {
                        val nombreFinal =
                            if (idViejo == Perfiles.PRINCIPAL) {
                                nombre.take(Perfiles.MAX_LETRAS - 8) + " " +
                                        context.getString(R.string.copia_sufijo)
                            } else nombre
                        Perfiles.crear(context, nombreFinal)?.id
                    }

                if (idNuevo == null) {
                    omitidos++
                    continue
                }
                restaurarPerfil(context, idNuevo, File(temporal, "p$idViejo"))
                hechos++
            }
            Resultado(true, hechos, omitidos)
        } catch (e: Exception) {
            Log.e(TAG, "No se ha podido restaurar la copia de seguridad", e)
            Resultado(false)
        } finally {
            temporal.deleteRecursively()
        }
    }

    // Descomprime en una carpeta temporal, sin dejar salir ningún archivo de ella
    private fun descomprimir(entrada: InputStream, carpeta: File) {
        val raiz = carpeta.canonicalPath + File.separator
        val restante = longArrayOf(LIMITE_BYTES)
        ZipInputStream(entrada.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val destino = File(carpeta, entry.name)
                    if (!destino.canonicalPath.startsWith(raiz)) {
                        throw SecurityException("Ruta no válida en la copia: ${entry.name}")
                    }
                    destino.parentFile?.mkdirs()
                    destino.outputStream().use { salida ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val n = zip.read(buffer)
                            if (n < 0) break
                            restante[0] -= n.toLong()
                            if (restante[0] < 0) throw IOException("Copia demasiado grande")
                            salida.write(buffer, 0, n)
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    private fun vaciarPrincipal(context: Context) {
        quitarAjustes(context, Perfiles.PRINCIPAL)
        val base = Perfiles.carpetaDe(context, Perfiles.PRINCIPAL)
        for (f in archivosDe(base, Perfiles.PRINCIPAL)) f.delete()
    }

    private fun quitarAjustes(context: Context, id: Int) {
        val prefs = Perfiles.prefsDe(context, id)
        val editor = prefs.edit()
        for (clave in prefs.all.keys) {
            if (!protegida(clave, id)) editor.remove(clave)
        }
        editor.commit()
    }

    private fun restaurarPerfil(context: Context, id: Int, origen: File) {
        // Ajustes
        val archivoAjustes = File(origen, "ajustes.json")
        if (archivoAjustes.exists()) {
            quitarAjustes(context, id)
            val editor = Perfiles.prefsDe(context, id).edit()
            val array = JSONArray(archivoAjustes.readText())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val clave = obj.getString("k")
                if (protegida(clave, id)) continue
                when (obj.getString("t")) {
                    "b" -> editor.putBoolean(clave, obj.getBoolean("v"))
                    "i" -> editor.putInt(clave, obj.getInt("v"))
                    "l" -> editor.putLong(clave, obj.getLong("v"))
                    "f" -> editor.putFloat(clave, obj.getDouble("v").toFloat())
                    "s" -> editor.putString(clave, obj.getString("v"))
                    "c" -> {
                        val valores = obj.getJSONArray("v")
                        val conjunto = HashSet<String>()
                        for (j in 0 until valores.length()) conjunto.add(valores.getString(j))
                        editor.putStringSet(clave, conjunto)
                    }
                }
            }
            editor.commit()
        }

        // Archivos: frases, pictogramas propios, voces
        val archivos = File(origen, "archivos")
        if (archivos.exists()) {
            val destino = Perfiles.carpetaDe(context, id)
            val raiz = destino.canonicalPath + File.separator
            for (f in archivos.walkTopDown()) {
                if (!f.isFile) continue
                val copia = File(destino, f.relativeTo(archivos).path)
                if (!copia.canonicalPath.startsWith(raiz)) continue
                copia.parentFile?.mkdirs()
                f.copyTo(copia, overwrite = true)
            }
        }
    }
}