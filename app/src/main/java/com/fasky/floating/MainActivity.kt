package com.fasky.floating

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("fasky", MODE_PRIVATE) }
    private lateinit var status: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(0xFF100F27.toInt())
        }
        root.addView(TextView(this).apply {
            text = "✦  FASKY"; textSize = 30f; setTextColor(0xFFD8C8FF.toInt())
        })
        root.addView(TextView(this).apply {
            text = "FLOATING WEB  •  ANDROID 16"; textSize = 13f
            setTextColor(0xFF9CCEFF.toInt()); setPadding(0, 8, 0, 28)
        })
        status = TextView(this).apply { textSize = 14f; setTextColor(-1); setPadding(0, 12, 0, 18) }
        root.addView(status)
        root.addView(btn("IZINKAN TAMPIL DI ATAS APLIKASI") { requestOverlay() })
        root.addView(btn("AKTIFKAN FLOATING FASKY") { startFasky() })
        root.addView(btn("MATIKAN FLOATING") { stopService(Intent(this, FloatingService::class.java)); refresh() })
        val auto = CheckBox(this).apply {
            text = "Aktif otomatis setelah HP dinyalakan"; setTextColor(-1)
            isChecked = prefs.getBoolean("auto_start", false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("auto_start", checked).apply() }
        }
        root.addView(auto)
        root.addView(TextView(this).apply {
            text = "Fasky memakai izin tampil di atas aplikasi lain agar tombol mengambang tetap terlihat saat kamu membuka aplikasi lain."
            textSize = 12f; setTextColor(0xFFB8B3D2.toInt()); setPadding(0, 22, 0, 0)
        })
        setContentView(root); refresh()
    }
    private fun btn(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }
    private fun requestOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } else refresh()
    }
    private fun startFasky() {
        if (!Settings.canDrawOverlays(this)) { requestOverlay(); return }
        val i = Intent(this, FloatingService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        refresh()
    }
    private fun refresh() {
        status.text = if (Settings.canDrawOverlays(this)) "Izin overlay: sudah aktif ✓" else "Izin overlay: belum diberikan"
    }
}
