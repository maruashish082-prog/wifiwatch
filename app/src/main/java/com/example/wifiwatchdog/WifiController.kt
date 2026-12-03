package com.example.wifiwatchdog

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Android 10+ blocks normal apps from turning Wi-Fi on/off directly.
 * Shizuku lets this app run the shell command "svc wifi enable|disable"
 * with shell privileges, without root.
 */
object WifiController {

    /** checkSelfPermission() throws when the Shizuku service is not running; the catch reports that as false. */
    fun hasShizuku(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) {
        false
    }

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
