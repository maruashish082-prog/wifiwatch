package com.example.wifiwatchdog

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("cfg", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var intervalInput: EditText
    private lateinit var toggleButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = 48

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            gravity = Gravity.TOP
        }

        root.addView(TextView(this).apply {
            text = "Wi-Fi Watchdog"
            textSize = 24f
        })

        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, 32, 0, 32)
        }
        root.addView(status)

        root.addView(TextView(this).apply { text = "Check interval (seconds, minimum 10):" })
        intervalInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("interval", 30).toString())
        }
        root.addView(intervalInput)

        toggleButton = Button(this).apply {
            setOnClickListener { onToggleClicked() }
        }
        root.addView(toggleButton)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        // Ask Shizuku for permission if it is running but not yet granted
        try {
            // Throws if the Shizuku service is not running; the catch below handles that.
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(0)
            }
        } catch (e: Throwable) {
            // Shizuku not available; the status line explains it
        }
        refresh()
    }

    private fun onToggleClicked() {
        if (WatchdogService.running) {
            stopService(Intent(this, WatchdogService::class.java))
            Toast.makeText(this, "Monitoring stopped", Toast.LENGTH_SHORT).show()
        } else {
            val seconds = intervalInput.text.toString().toIntOrNull()
            if (seconds == null || seconds < 10) {
                Toast.makeText(this, "Enter a number of 10 or more", Toast.LENGTH_SHORT).show()
                return
            }
            prefs.edit().putInt("interval", seconds).apply()
            startForegroundService(Intent(this, WatchdogService::class.java))
        }
        // Give the service a moment to set its running flag before refreshing
        toggleButton.postDelayed({ refresh() }, 300)
    }

    private fun refresh() {
        val on = WatchdogService.running
        toggleButton.text = if (on) "Turn monitoring OFF" else "Turn monitoring ON"
        val shizuku = if (WifiController.hasShizuku()) {
            "Shizuku: ready"
        } else {
            "Shizuku: not ready. Install Shizuku, start it, and allow this app."
        }
        status.text = (if (on) "Monitoring is ON. Checks run only while Wi-Fi is connected.\n"
                       else "Monitoring is OFF.\n") + shizuku
    }
}
