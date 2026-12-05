package com.ahmetm4.hyperislandpro

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 9, 13)
        window.navigationBarColor = Color.rgb(8, 9, 13)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(22), dp(34), dp(22), dp(24))
            setBackgroundColor(Color.rgb(8, 9, 13))
        }
        root.addView(TextView(this).apply {
            text = "HYPERISLAND PRO  /  V3"
            setTextColor(Color.rgb(190, 165, 255))
            textSize = 13f
            letterSpacing = .16f
        })
        root.addView(TextView(this).apply {
            text = "A smarter island."
            setTextColor(Color.WHITE)
            textSize = 30f
            setPadding(0, dp(14), 0, dp(6))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "HyperOS-inspired floating music and notification experience"
            setTextColor(Color.LTGRAY)
            textSize = 14f
        })
        status = TextView(this).apply {
            setTextColor(Color.rgb(190, 165, 255))
            textSize = 13f
            setPadding(0, dp(24), 0, dp(12))
        }
        root.addView(status)
        fun addButton(label: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = label
                isAllCaps = false
                setOnClickListener { action() }
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(48, 40, 68))
                layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(10) }
            })
        }
        addButton("1 · Allow display over other apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        addButton("2 · Enable notification access") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        addButton("3 · Allow notifications") {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 33)
        }
        addButton("START HYPERISLAND") {
            if (!Settings.canDrawOverlays(this)) {
                status.text = "Overlay permission is required."
            } else {
                val intent = Intent(this, IslandOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                status.text = "Island service started."
            }
        }
        addButton("STOP HYPERISLAND") {
            stopService(Intent(this, IslandOverlayService::class.java))
            status.text = "Island stopped."
        }
        root.addView(TextView(this).apply {
            text = "Media controls require notification access. Notification previews are processed on-device. Some notification actions depend on the source app."
            setTextColor(Color.GRAY)
            textSize = 12f
            setPadding(0, dp(18), 0, 0)
        })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) {
            val overlay = Settings.canDrawOverlays(this)
            val listeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
            status.text = "Overlay: ${if (overlay) "READY" else "NOT ENABLED"}  ·  Notification access: ${if (listeners.contains(packageName)) "ON" else "OFF"}"
        }
    }
}
