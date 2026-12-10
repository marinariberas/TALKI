package com.example.talki

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class AcercaDeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_acerca_de)
        Pantalla.ajustarBordes(this, conTeclado = false)

        findViewById<Button>(R.id.btnVolverAcerca).setOnClickListener { finish() }

        // La versión se lee sola de la configuración de la app
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        findViewById<TextView>(R.id.txtVersion).text =
            getString(R.string.acerca_version, version ?: "1.0")
    }
}