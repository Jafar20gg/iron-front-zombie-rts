package com.example.game

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashReporter {
    private const val TAG = "IronFrontCrash"
    private const val PREFS_NAME = "iron_front_crash_prefs"
    private const val KEY_LAST_CRASH = "last_crash_trace"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    saveCrash(appContext, thread.name, throwable)
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to persist crash report", e)
                } finally {
                    previousHandler?.uncaughtException(thread, throwable)
                }
            }
            installed = true
        }
    }

    fun recordNonFatal(context: Context?, tag: String, throwable: Throwable) {
        Log.e(TAG, "[$tag] ${throwable.message}", throwable)
        if (context == null) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getString(KEY_LAST_CRASH, null).isNullOrBlank()) {
                val trace = formatTrace("NonFatal:$tag", throwable)
                prefs.edit().putString(KEY_LAST_CRASH, trace).apply()
            }
        } catch (_: Throwable) {
            // Never throw from diagnostic logging
        }
    }

    fun getLastCrash(context: Context): String? {
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH, null)
                ?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    fun clearLastCrash(context: Context) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .commit()
        } catch (_: Throwable) {
            // Ignore storage clear errors
        }
    }

    private fun saveCrash(context: Context, threadName: String, throwable: Throwable) {
        val trace = formatTrace(threadName, throwable)
        Log.e(TAG, trace)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CRASH, trace)
            .commit()
    }

    private fun formatTrace(threadName: String, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val time = try {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        } catch (_: Throwable) {
            "unknown-time"
        }
        return buildString {
            appendLine("Time: $time")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message}")
            appendLine("---")
            append(sw.toString().take(12_000))
        }
    }
}
