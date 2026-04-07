package com.pauvepe.teleprompterflow

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.util.Base64
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.ImageButton
import org.json.JSONArray
import kotlin.math.abs

class FloatingTeleprompterService : Service() {

    companion object {
        private const val CHANNEL_ID = "teleprompter_channel"
        private const val NOTIFICATION_ID = 2
        private const val ACTION_STOP = "com.pauvepe.teleprompterflow.STOP"
        const val EXTRA_GUION_BASE64 = "guion_base64"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: FrameLayout
    private var layoutParams: WindowManager.LayoutParams? = null

    // Touch tracking
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val guionB64 = intent?.getStringExtra(EXTRA_GUION_BASE64)
        if (guionB64 != null) {
            val guionJson = String(Base64.decode(guionB64, Base64.DEFAULT))
            showTeleprompter(guionJson)
        }

        return START_STICKY
    }

    private fun showTeleprompter(guionJson: String) {
        if (::floatingView.isInitialized) {
            try { windowManager.removeView(floatingView) } catch (e: Exception) {}
        }

        val density = resources.displayMetrics.density
        
        // Main Container
        floatingView = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC111111")) // Dark with 80% alpha
                cornerRadius = 16 * density
            }
            elevation = 10 * density
        }

        // Close Button
        val closeBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            setPadding(8, 8, 8, 8)
            setOnClickListener { stopSelf() }
        }
        val closeParams = FrameLayout.LayoutParams(
            (32 * density).toInt(), (32 * density).toInt(), Gravity.TOP or Gravity.END
        ).apply { 
            topMargin = (4 * density).toInt()
            rightMargin = (4 * density).toInt()
        }
        floatingView.addView(closeBtn, closeParams)

        // ScrollView for Text
        val scrollView = ScrollView(this).apply {
            setPadding((16 * density).toInt(), (32 * density).toInt(), (16 * density).toInt(), (16 * density).toInt())
        }
        
        val contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        try {
            val array = JSONArray(guionJson)
            for (i in 0 until array.length()) {
                val item = array.get(i)
                val text = if (item is String) item else {
                    val obj = item as org.json.JSONObject
                    obj.optString("texto", "")
                }
                
                if (text == "-- CORTE --") {
                    val divider = View(this).apply {
                        setBackgroundColor(Color.parseColor("#33FFFFFF"))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                            setMargins(0, (12 * density).toInt(), 0, (12 * density).toInt())
                        }
                    }
                    contentLayout.addView(divider)
                    continue
                }

                val textView = TextView(this).apply {
                    this.text = text.replace("**", "")
                    setTextColor(Color.WHITE)
                    textSize = 18f
                    setLineSpacing(0f, 1.2f)
                    setPadding(0, 0, 0, (8 * density).toInt())
                }
                contentLayout.addView(textView)
            }
        } catch (e: Exception) {
            val errView = TextView(this).apply {
                text = "Error al cargar guion"
                setTextColor(Color.RED)
            }
            contentLayout.addView(errView)
        }

        scrollView.addView(contentLayout)
        floatingView.addView(scrollView)

        // Window Layout
        val screenWidth = resources.displayMetrics.widthPixels
        val width = (screenWidth * 0.85).toInt()
        val height = (300 * density).toInt()

        layoutParams = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (100 * density).toInt()
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager.addView(floatingView, layoutParams)
        setupTouchListener()
    }

    private fun setupTouchListener() {
        floatingView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams!!.x
                    initialY = layoutParams!!.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layoutParams!!.x = initialX + (event.rawX - initialTouchX).toInt()
                    layoutParams!!.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(floatingView, layoutParams)
                    true
                }
                else -> false
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Teleprompter", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Teleprompter Flow")
            .setContentText("Guion flotante activo")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        try { windowManager.removeView(floatingView) } catch (e: Exception) {}
    }
}
