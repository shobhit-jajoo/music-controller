package com.example.musiccontroler

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    // Note: We changed these from Button to TextView
    private lateinit var btnOverlay: TextView
    private lateinit var btnNotification: TextView
    private lateinit var btnStart: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnOverlay = findViewById(R.id.btnOverlayPermission)
        btnNotification = findViewById(R.id.btnNotificationPermission)
        btnStart = findViewById(R.id.btnStartService)

        // Paint the Launch button Spotify Green with heavily rounded corners
        btnStart.background = createRoundedBg("#1DB954", 64f) 

        btnOverlay.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Overlay already granted!", Toast.LENGTH_SHORT).show()
            }
        }

        btnNotification.setOnClickListener {
            if (!isNotificationServiceEnabled()) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } else {
                Toast.makeText(this, "Media access already granted!", Toast.LENGTH_SHORT).show()
            }
        }

        btnStart.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please grant Overlay Permission first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isNotificationServiceEnabled()) {
                Toast.makeText(this, "Please grant Media Access first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val intent = Intent(this, FloatingService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            finish() 
        }
    }

    override fun onResume() {
        super.onResume()
        updateButtonStates()
    }

    private fun updateButtonStates() {
        // If granted, paint green. If not, paint dark grey.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
            btnOverlay.text = "1. Display Overlay (Granted) ✅"
            btnOverlay.background = createRoundedBg("#2E7D32", 24f) // Dark Green
        } else {
            btnOverlay.text = "1. Grant Display Overlay"
            btnOverlay.background = createRoundedBg("#333333", 24f) // Dark Grey
        }

        if (isNotificationServiceEnabled()) {
            btnNotification.text = "2. Media Access (Granted) ✅"
            btnNotification.background = createRoundedBg("#2E7D32", 24f)
        } else {
            btnNotification.text = "2. Grant Media Access"
            btnNotification.background = createRoundedBg("#333333", 24f)
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val cn = ComponentName(this, NotificationListener::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(cn.flattenToString())
    }

    // --- NEW: A MAGIC FUNCTION TO DRAW ROUNDED CORNERS ---
    private fun createRoundedBg(colorHex: String, cornerRadius: Float): GradientDrawable {
        val shape = GradientDrawable()
        shape.shape = GradientDrawable.RECTANGLE
        shape.setColor(Color.parseColor(colorHex))
        shape.cornerRadius = cornerRadius
        return shape
    }
}