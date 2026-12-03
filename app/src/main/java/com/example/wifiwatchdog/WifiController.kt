package com.example.wifiwatchdog

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/** What the app can currently do with Shizuku. */
enum class ShizukuState { NOT_RUNNING, NO_PERMISSION, READY }

/**
 * Android 10+ blocks normal apps from turning Wi-Fi on/off directly.
 * Shizuku lets this app run the shell command "svc wifi enable|disable"
 * with shell privileges, without root.
 */
object WifiController {

    /**
     * pingBinder() is false until the Shizuku service has connected to this app.
     * checkSelfPermission() must only be called after that, otherwise it throws.
     */
    fun shizukuState(): ShizukuState = try {
        when {
            !Shizuku.pingBinder() -> ShizukuState.NOT_RUNNING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
            else -> ShizukuState.NO_PERMISSION
        }
    } catch (e: Throwable) {
        ShizukuState.NOT_RUNNING
    }

    fun hasShizuku(): Boolean = shizukuState() == ShizukuState.READY

    /** Returns true if the command ran successfully. Blocking call: run off the main thread. */
    fun setWifi(enabled: Boolean): Boolean = try {
        val cmd = "svc wifi " + if (enabled) "enable" else "disable"
        // Shizuku.newProcess is part of the Shizuku API; it is looked up by reflection
        // because its visibility differs between Shizuku releases.
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        m.isAccessible = true
        val process = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        process.waitFor() == 0
    } catch (e: Throwable) {
        false
    }
}
