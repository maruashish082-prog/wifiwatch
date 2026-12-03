package com.example.wifiwatchdog

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Typeface
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("cfg", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 2000)
        }
    }

    private val colorGreen = Color.parseColor("#1E8E3E")
    private val colorRed = Color.parseColor("#D93025")
    private val colorBlue = Color.parseColor("#1A73E8")
    private val colorGrey = Color.parseColor("#5F6368")
    private val colorText = Color.parseColor("#202124")
    private val colorPage = Color.parseColor("#F3F5F9")

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var shizukuText: TextView
    private lateinit var intervalInput: EditText
    private lateinit var toggleButton: Button
    private lateinit var logScroll: ScrollView
    private lateinit var logText: TextView
    private var lastLog: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())

        // Shizuku connects a little after launch. Ask for permission as soon as it is connected,
        // because checkSelfPermission() cannot run before then.
        try {
            Shizuku.addBinderReceivedListenerSticky { requestShizukuPermission() }
        } catch (e: Throwable) {
            // Shizuku classes unavailable; the status line explains it
        }

        // Android 13+ hides foreground-service notifications unless this is granted
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        requestShizukuPermission()
        handler.post(ticker)
    }

    private fun requestShizukuPermission() {
        try {
            if (WifiController.shizukuState() == ShizukuState.NO_PERMISSION) {
                Shizuku.requestPermission(0)
            }
        } catch (e: Throwable) {
            // Shizuku not available; the status line explains it
        }
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    private fun buildUi(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorPage)
            setPadding(dp(16), dp(20), dp(16), dp(16))
        }

        root.addView(TextView(this).apply {
            text = "Wi-Fi Watchdog"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(colorText)
        })
        root.addView(TextView(this).apply {
            text = "Restarts Wi-Fi when it is connected but has no internet."
            textSize = 14f
            setTextColor(colorGrey)
        }, vlp(top = 2, bottom = 12))

        // Status card
        val statusCard = card()
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusDot = View(this)
        statusRow.addView(statusDot, LinearLayout.LayoutParams(dp(12), dp(12)).apply { rightMargin = dp(10) })
        statusText = TextView(this).apply {
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        statusRow.addView(statusText)
        statusCard.addView(statusRow)
        shizukuText = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(8), 0, 0)
        }
        statusCard.addView(shizukuText)
        root.addView(statusCard, vlp(bottom = 12))

        // Settings card
        val settingsCard = card()
        settingsCard.addView(TextView(this).apply {
            text = "Check interval (seconds, minimum 10)"
            textSize = 14f
            setTextColor(colorGrey)
        })
        intervalInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            textSize = 18f
            setText(prefs.getInt("interval", 30).toString())
        }
        settingsCard.addView(intervalInput)
        toggleButton = Button(this).apply {
            isAllCaps = false
            textSize = 16f
            setTextColor(Color.WHITE)
            setOnClickListener { onToggleClicked() }
        }
        settingsCard.addView(toggleButton, vlp(top = 12))
        root.addView(settingsCard, vlp(bottom = 12))

        // Event log card fills the rest of the screen, at the bottom
        val logCard = card()
        val logHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        logHeader.addView(TextView(this).apply {
            text = "Wi-Fi event log"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(colorText)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        logHeader.addView(Button(this).apply {
            text = "Clear"
            isAllCaps = false
            setOnClickListener {
                EventLog.clear(this@MainActivity)
                lastLog = null
                refresh()
            }
        })
        logCard.addView(logHeader)
        logScroll = ScrollView(this)
        logText = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setTextColor(colorText)
            setTextIsSelectable(true)
        }
        logScroll.addView(logText)
        logCard.addView(logScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(logCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        return root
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

        val accent = if (on) colorGreen else colorGrey
        statusDot.background = shape(accent, oval = true)
        statusText.text = if (on) "Monitoring is ON" else "Monitoring is OFF"
        statusText.setTextColor(accent)

        when (WifiController.shizukuState()) {
            ShizukuState.READY -> {
                shizukuText.text = "Shizuku: ready"
                shizukuText.setTextColor(colorGreen)
            }
            ShizukuState.NO_PERMISSION -> {
                shizukuText.text = "Shizuku is running, but this app is not allowed yet. " +
                    "Tap Allow in the Shizuku prompt, or open Shizuku > Apps and allow Wi-Fi Watchdog."
                shizukuText.setTextColor(colorRed)
            }
            ShizukuState.NOT_RUNNING -> {
                shizukuText.text = "Shizuku is not running. Open the Shizuku app and start it " +
                    "(Wireless debugging), then come back here."
                shizukuText.setTextColor(colorRed)
            }
        }

        toggleButton.text = if (on) "Stop monitoring" else "Start monitoring"
        toggleButton.background = shape(if (on) colorRed else colorBlue, radiusDp = 10)

        val log = EventLog.read(this)
        if (log != lastLog) {
            lastLog = log
            logText.text = if (log.isEmpty()) "No events yet. Start monitoring to see Wi-Fi events here." else log
            logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = shape(Color.WHITE, radiusDp = 12)
        elevation = dp(2).toFloat()
    }

    private fun shape(color: Int, radiusDp: Int = 0, oval: Boolean = false): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            if (oval) setShape(GradientDrawable.OVAL) else cornerRadius = dp(radiusDp).toFloat()
        }

    private fun vlp(top: Int = 0, bottom: Int = 0) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply {
        topMargin = dp(top)
        bottomMargin = dp(bottom)
    }
}
