package com.example.wifiwatchdog

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import java.net.HttpURLConnection
import java.net.URL

class WatchdogService : Service() {

    companion object {
        @Volatile
        var running = false
        private const val CHANNEL_ID = "watchdog"
        private const val NOTIF_ID = 1
        private const val CHECK_URL = "https://connectivitycheck.gstatic.com/generate_204"
        private const val FAILS_BEFORE_RESTART = 2
    }

    private lateinit var cm: ConnectivityManager
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var notifManager: NotificationManager

    // Set only while a Wi-Fi network is connected. No Wi-Fi = no checks.
    @Volatile
    private var wifiNetwork: Network? = null
    private var worker: Thread? = null

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            wifiNetwork = network
            EventLog.add(this@WatchdogService, "Wi-Fi connected")
        }

        override fun onLost(network: Network) {
            if (wifiNetwork == network) {
                wifiNetwork = null
                EventLog.add(this@WatchdogService, "Wi-Fi DISCONNECTED")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        cm = getSystemService(ConnectivityManager::class.java)
        prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        notifManager = getSystemService(NotificationManager::class.java)
        notifManager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Wi-Fi watchdog", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_STICKY
        running = true

        val notif = buildNotification("Monitoring Wi-Fi")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        EventLog.add(this, "Monitoring started (every ${intervalMs() / 1000} s)")

        cm.registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
            wifiCallback
        )

        worker = Thread { loop() }.apply { isDaemon = true; start() }
        return START_STICKY
    }

    private fun intervalMs(): Long {
        val seconds = prefs.getInt("interval", 30).coerceAtLeast(10)
        return seconds * 1000L
    }

    private fun loop() {
        var failures = 0
        while (running) {
            try {
                Thread.sleep(intervalMs())
            } catch (e: InterruptedException) {
                break
            }
            val net = wifiNetwork ?: run {
                failures = 0          // Wi-Fi not connected: do nothing
                null
            } ?: continue

            if (hasInternet(net)) {
                failures = 0
            } else {
                failures++
                EventLog.add(this, "No internet on Wi-Fi (failed check $failures of $FAILS_BEFORE_RESTART)")
                if (failures >= FAILS_BEFORE_RESTART) {
                    failures = 0
                    restartWifi()
                }
            }
        }
    }

    /** Checks internet through the Wi-Fi network itself, not mobile data. */
    private fun hasInternet(net: Network): Boolean = try {
        val conn = net.openConnection(URL(CHECK_URL)) as HttpURLConnection
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.instanceFollowRedirects = false
        val code = conn.responseCode
        conn.disconnect()
        code == 204
    } catch (e: Exception) {
        false
    }

    private fun restartWifi() {
        notifManager.notify(NOTIF_ID, buildNotification("No internet on Wi-Fi. Restarting Wi-Fi..."))
        if (!WifiController.hasShizuku()) {
            EventLog.add(this, "Wi-Fi restart skipped: Shizuku not ready")
            notifManager.notify(NOTIF_ID, buildNotification("Shizuku not running or not allowed"))
            return
        }
        EventLog.add(this, "Restarting Wi-Fi (off, then on)")
        WifiController.setWifi(false)
        Thread.sleep(5000)
        WifiController.setWifi(true)
        Thread.sleep(20000)  // give Wi-Fi time to reconnect
        EventLog.add(this, "Wi-Fi restart finished")
        notifManager.notify(NOTIF_ID, buildNotification("Monitoring Wi-Fi"))
    }

    private fun buildNotification(text: String): Notification {
        val builder = Notification.Builder(this, CHANNEL_ID)
        return builder
            .setContentTitle("Wi-Fi Watchdog")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        try {
            cm.unregisterNetworkCallback(wifiCallback)
        } catch (e: Exception) {
            // already unregistered
        }
        EventLog.add(this, "Monitoring stopped")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
