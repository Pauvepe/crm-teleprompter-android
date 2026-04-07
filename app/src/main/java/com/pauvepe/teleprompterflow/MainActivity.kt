package com.pauvepe.teleprompterflow

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    companion object {
        private const val DRAW_OVER_OTHER_APPS_REQUEST_CODE = 1234
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // UI sencilla para configuración
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(40, 40, 40, 40)
            setBackgroundColor(android.graphics.Color.parseColor("#111111"))
        }

        val title = android.widget.TextView(this).apply {
            text = "Teleprompter Flow"
            textSize = 24f
            setTextColor(android.graphics.Color.WHITE)
            gravity = android.view.Gravity.CENTER
            setPadding(0, 0, 0, 40)
        }
        layout.addView(title)

        val btnPermission = Button(this).apply {
            text = "Conceder Permiso de Flotado"
            setOnClickListener { checkOverlayPermission() }
        }
        layout.addView(btnPermission)

        setContentView(layout)

        // Manejar el Intent de apertura desde el CRM
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data: Uri? = intent?.data
        if (data != null && data.scheme == "crm-teleprompter" && data.host == "open") {
            val guionB64 = data.getQueryParameter("data")
            if (guionB64 != null) {
                if (Settings.canDrawOverlays(this)) {
                    val serviceIntent = Intent(this, FloatingTeleprompterService::class.java).apply {
                        putExtra(FloatingTeleprompterService.EXTRA_GUION_BASE64, guionB64)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(serviceIntent)
                    } else {
                        startService(serviceIntent)
                    }
                    finish() // Cerrar la app y dejar solo el teleprompter
                } else {
                    Toast.makeText(this, "Primero concede el permiso de flotado", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun checkOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, DRAW_OVER_OTHER_APPS_REQUEST_CODE)
        } else {
            Toast.makeText(this, "Permiso ya concedido", Toast.LENGTH_SHORT).show()
        }
    }
}
