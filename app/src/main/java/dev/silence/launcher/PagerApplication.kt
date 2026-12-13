package dev.silence.launcher

import android.app.Application
import android.content.Intent
import android.util.Log

class PagerApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashGuard()
    }

    private fun installCrashGuard() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("SilenceCrashGuard", "Unhandled crash on ${thread.name}", throwable)
            runCatching {
                val homeIntent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra(EXTRA_CRASH_RECOVERY, throwable.javaClass.simpleName ?: "Error")
                }
                startActivity(homeIntent)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val EXTRA_CRASH_RECOVERY = "silence_crash_recovery"
    }
}
