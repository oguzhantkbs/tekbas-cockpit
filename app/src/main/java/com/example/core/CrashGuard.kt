package com.example.core

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TekbasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
    }
}

object CrashGuard {
    private const val LOG_FILE = "crash_log.txt"
    private const val PREFS_NAME = "tekbas_crash_guard"
    private const val KEY_LAST_CRASH_MS = "last_crash_ms"
    private const val KEY_RAPID_COUNT = "rapid_crash_count"

    @Volatile
    var isSafeRecoveryBoot: Boolean = false
        private set

    fun install(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rapidCount = prefs.getInt(KEY_RAPID_COUNT, 0)
        val lastCrashMs = prefs.getLong(KEY_LAST_CRASH_MS, 0L)
        val now = System.currentTimeMillis()

        if (rapidCount >= 2 && (now - lastCrashMs) < 30_000L) {
            isSafeRecoveryBoot = true
        }

        Handler(Looper.getMainLooper()).postDelayed({
            runCatching { prefs.edit().putInt(KEY_RAPID_COUNT, 0).apply() }
        }, 15_000L)

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val crashTime = System.currentTimeMillis()
                val prevTime = prefs.getLong(KEY_LAST_CRASH_MS, 0L)
                val nextCount = if (crashTime - prevTime < 12_000L) prefs.getInt(KEY_RAPID_COUNT, 0) + 1 else 1
                prefs.edit()
                    .putLong(KEY_LAST_CRASH_MS, crashTime)
                    .putInt(KEY_RAPID_COUNT, nextCount)
                    .commit()

                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(crashTime))
                val header = "[$stamp] SDK=${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE}) ${Build.MANUFACTURER} ${Build.MODEL} / ${Build.BOARD} Thread=${thread.name}"
                val trace = throwable.stackTraceToString().take(2000)
                File(appContext.filesDir, LOG_FILE).writeText("$header\n$trace")
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun getLastCrash(context: Context): String {
        val file = File(context.applicationContext.filesDir, LOG_FILE)
        return if (file.exists()) file.readText() else "Kayıtlı çökme hatası yok."
    }

    fun clearCrash(context: Context) {
        runCatching {
            File(context.applicationContext.filesDir, LOG_FILE).delete()
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(KEY_RAPID_COUNT, 0).apply()
            isSafeRecoveryBoot = false
        }
    }
}