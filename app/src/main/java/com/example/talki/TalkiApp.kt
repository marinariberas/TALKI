package com.example.talki

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.annotation.RequiresApi
import java.util.WeakHashMap

// Se ejecuta al arrancar la app. Aplica el tema de colores elegido a cada pantalla
// antes de crearla, y vuelve a crear las pantallas que quedaron detrás cuando se
// cambia de tema.
class TalkiApp : Application() {

    override fun onCreate() {
        super.onCreate()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {

            // Qué tema tenía cada pantalla cuando se creó
            private val temaDeCadaPantalla = WeakHashMap<Activity, Int>()

            @RequiresApi(Build.VERSION_CODES.Q)
            override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
                val modo = Tema.modo(activity)
                temaDeCadaPantalla[activity] = modo
                Tema.estilo(modo)?.let { activity.setTheme(it) }
            }

            override fun onActivityResumed(activity: Activity) {
                // Si se cambió el tema mientras esta pantalla estaba detrás, se recrea
                val aplicado = temaDeCadaPantalla[activity]
                if (aplicado != null && aplicado != Tema.modo(activity)) {
                    activity.recreate()
                    return
                }

                // La barra de frase lleva un color fijo: se adapta al tema
                val textoFrase = activity.findViewById<View>(R.id.txtFrase)
                val barra = textoFrase?.parent?.parent as? View
                if (barra != null) Tema.estilizarBarra(activity, barra)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}