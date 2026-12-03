package com.example.wifiwatchdog

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last events (Wi-Fi connect/disconnect, failed checks, restarts) so the
 * screen can show them even though the service runs in the background.
 */
object EventLog {
    private const val PREFS = "log"
    private const val KEY = "lines"
    private const val MAX_LINES = 300
    private val timeFormat = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US)

    @Synchronized
    fun add(context: Context, message: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = prefs.getString(KEY, "") ?: ""
        val lines = if (old.isEmpty()) mutableListOf() else old.split("\n").toMutableList()
        lines.add(timeFormat.format(Date()) + "  " + message)
        while (lines.size > MAX_LINES) lines.removeAt(0)
        prefs.edit().putString(KEY, lines.joinToString("\n")).apply()
    }

    fun read(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""

    @Synchronized
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
