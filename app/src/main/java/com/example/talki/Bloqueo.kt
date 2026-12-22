package com.example.talki

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.util.Log

// Bloqueo de la app con "fijar pantalla" de Android: no se puede salir de TALKI
// con los botones de inicio o recientes.
object Bloqueo {

    private const val TAG = "TALKI"

    // ¿Está la app fijada ahora mismo?
    fun activo(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        } catch (e: Exception) {
            false
        }
    }

    // Android enseña su propio aviso de confirmación
    fun activar(activity: Activity): Boolean {
        return try {
            activity.startLockTask()
            true
        } catch (e: Exception) {
            Log.w(TAG, "No se ha podido fijar la pantalla", e)
            false
        }
    }

    fun quitar(activity: Activity): Boolean {
        return try {
            activity.stopLockTask()
            true
        } catch (e: Exception) {
            Log.w(TAG, "No se ha podido quitar el bloqueo", e)
            false
        }
    }
}