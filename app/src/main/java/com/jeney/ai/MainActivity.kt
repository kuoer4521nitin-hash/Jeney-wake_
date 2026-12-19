package com.jeney.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("jeney", MODE_PRIVATE)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        root.addView(TextView(this).apply { text = "JENEY AI"; textSize = 26f })

        val tokIn = EditText(this).apply {
            hint = "Jeney token (Termux se paste karo)"
            setText(prefs.getString("token", ""))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine()
        }
        status = TextView(this).apply { text = "Stopped"; textSize = 16f }
        val start = Button(this).apply { text = "Start Hey Jenny" }
        val stop = Button(this).apply { text = "Stop" }
        val acc = Button(this).apply { text = "Accessibility settings kholo" }
        val cancel = Button(this).apply { text = "Phone ka kaam roko" }

        root.addView(tokIn)
        root.addView(start)
        root.addView(stop)
        root.addView(acc)
        root.addView(cancel)
        root.addView(status)

        start.setOnClickListener {
            prefs.edit().putString("token", tokIn.text.toString().trim()).apply()
            if (hasMic()) launch() else requestPermissions(perms(), 1)
        }
        stop.setOnClickListener {
            stopService(Intent(this, WakeService::class.java))
            status.text = "Stopped"
        }
        acc.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        cancel.setOnClickListener { Agent.cancel = true; status.text = "Roka ja raha hai..." }
        WakeService.onStatus = { s -> runOnUiThread { status.text = s } }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun hasMic() =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun perms() =
        if (Build.VERSION.SDK_INT >= 33)
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        else arrayOf(Manifest.permission.RECORD_AUDIO)

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (hasMic()) launch() else status.text = "Mic permission chahiye"
    }

    private fun launch() {
        startForegroundService(Intent(this, WakeService::class.java))
        status.text = "Starting..."
    }
}
