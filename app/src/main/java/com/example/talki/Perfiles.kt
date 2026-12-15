package com.example.talki

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// Perfiles de usuario: cada niño tiene sus propios favoritos, frases, pictogramas propios,
// voces grabadas y ajustes. El PIN, el idioma y la pantalla encendida son comunes.
//
// El perfil principal (id 1) usa los mismos archivos de siempre, así que los datos que ya
// existían siguen siendo suyos y no hace falta migrar nada. Los demás usan los suyos aparte.
object Perfiles {

    const val PRINCIPAL = 1
    const val MAXIMO = 5
    const val MAX_LETRAS = 20

    private const val TAG = "TALKI"
    private const val PREFS_GLOBAL = "talki_prefs"
    private const val K_LISTA = "perfiles_lista"
    private const val K_ACTIVO = "perfil_activo"
    private const val K_SIGUIENTE = "perfil_siguiente"

    class Perfil(val id: Int, val nombre: String)

    private fun global(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_GLOBAL, Context.MODE_PRIVATE)

    private fun nombrePrefs(id: Int): String =
        if (id == PRINCIPAL) PREFS_GLOBAL else "talki_prefs_p$id"

    // ---------- Lista de perfiles ----------

    // Los perfiles que hay. El principal existe siempre, aunque no se haya guardado.
    fun lista(context: Context): List<Perfil> {
        val resultado = mutableListOf<Perfil>()
        val texto = global(context).getString(K_LISTA, null)
        if (texto != null) {
            try {
                val array = JSONArray(texto)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    resultado.add(Perfil(obj.getInt("id"), obj.getString("nombre")))
                }
            } catch (e: Exception) {
                Log.e(TAG, "No se ha podido leer la lista de perfiles", e)
            }
        }
        if (resultado.none { it.id == PRINCIPAL }) {
            resultado.add(0, Perfil(PRINCIPAL, context.getString(R.string.perfil_principal)))
        }
        return resultado
    }

    private fun guardarLista(context: Context, lista: List<Perfil>) {
        val array = JSONArray()
        for (perfil in lista) {
            val obj = JSONObject()
            obj.put("id", perfil.id)
            obj.put("nombre", perfil.nombre)
            array.put(obj)
        }
        global(context).edit().putString(K_LISTA, array.toString()).apply()
    }

    // ---------- Perfil activo ----------

    // Solo se lee un número, para que sea rápido (se consulta muy a menudo)
    fun activo(context: Context): Int = global(context).getInt(K_ACTIVO, PRINCIPAL)

    fun perfilActivo(context: Context): Perfil {
        val id = activo(context)
        val todos = lista(context)
        return todos.firstOrNull { it.id == id } ?: todos.first { it.id == PRINCIPAL }
    }

    fun cambiar(context: Context, id: Int) {
        global(context).edit().putInt(K_ACTIVO, id).apply()
    }

    // ---------- Crear, renombrar y borrar ----------

    // Devuelve el perfil nuevo, o null si ya hay el máximo
    fun crear(context: Context, nombre: String): Perfil? {
        val todos = lista(context).toMutableList()
        if (todos.size >= MAXIMO) return null

        var id = global(context).getInt(K_SIGUIENTE, 2)
        while (todos.any { it.id == id }) id++
        global(context).edit().putInt(K_SIGUIENTE, id + 1).apply()

        val perfil = Perfil(id, nombre)
        todos.add(perfil)
        guardarLista(context, todos)
        return perfil
    }

    fun renombrar(context: Context, id: Int, nombre: String) {
        val nueva = lista(context).map { if (it.id == id) Perfil(id, nombre) else it }
        guardarLista(context, nueva)
    }

    // Borra el perfil y todos sus datos. El principal no se puede borrar.
    fun eliminar(context: Context, id: Int): Boolean {
        if (id == PRINCIPAL) return false

        guardarLista(context, lista(context).filter { it.id != id })
        try {
            context.deleteSharedPreferences(nombrePrefs(id))
            File(context.filesDir, "perfil_$id").deleteRecursively()
        } catch (e: Exception) {
            Log.e(TAG, "No se han podido borrar los datos del perfil $id", e)
        }
        if (activo(context) == id) cambiar(context, PRINCIPAL)
        return true
    }

    // ---------- Dónde guarda sus datos el perfil activo ----------

    // Ajustes, favoritos y ocultos del perfil activo
    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(nombrePrefs(activo(context)), Context.MODE_PRIVATE)

    // Carpeta de archivos del perfil activo (frases, pictogramas propios y voces)
    fun carpeta(context: Context): File {
        val id = activo(context)
        if (id == PRINCIPAL) return context.filesDir
        val carpeta = File(context.filesDir, "perfil_$id")
        if (!carpeta.exists()) carpeta.mkdirs()
        return carpeta
    }
    // ---------- Para la copia de seguridad (cualquier perfil, no solo el activo) ----------

    fun prefsDe(context: Context, id: Int): SharedPreferences =
        context.getSharedPreferences(nombrePrefs(id), Context.MODE_PRIVATE)

    fun carpetaDe(context: Context, id: Int): File {
        if (id == PRINCIPAL) return context.filesDir
        val carpeta = File(context.filesDir, "perfil_$id")
        if (!carpeta.exists()) carpeta.mkdirs()
        return carpeta
    }

    // Claves del archivo común que no pertenecen al perfil principal
    val CLAVES_COMUNES = setOf(K_LISTA, K_ACTIVO, K_SIGUIENTE)
}