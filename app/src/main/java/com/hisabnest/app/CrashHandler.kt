package com.hisabnest.app

import android.content.Context
import android.content.Intent
import android.os.Process
import android.util.Log
import kotlin.system.exitProcess

/**
 * Last-resort handler: opens the crash screen with the error details instead
 * of silently closing. Financial data is never included in the report.
 */
object CrashHandler {

    fun install(context: Context) {
        val appContext = context.applicationContext
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            // M8: also log to Crashlytics, but only when Firebase is
            // configured AND the user opted in (consent mirrored to
            // plain preferences by CloudRepository.applyConsent).
            try {
                val consented = appContext
                    .getSharedPreferences("cloud_consent", Context.MODE_PRIVATE)
                    .getBoolean("crashlytics", false)
                if (consented &&
                    com.hisabnest.app.cloud.FirebaseAvailability
                        .isReady(appContext)
                ) {
                    com.google.firebase.crashlytics.FirebaseCrashlytics
                        .getInstance().recordException(throwable)
                }
            } catch (_: Throwable) {
                // Crash reporting must never block the crash screen.
            }
            try {
                val intent = Intent(appContext, CrashActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra(
                        CrashActivity.EXTRA_STACK_TRACE,
                        Log.getStackTraceString(throwable)
                    )
                }
                appContext.startActivity(intent)
            } catch (_: Throwable) {
                // If even the crash screen cannot open, just exit below.
            } finally {
                Process.killProcess(Process.myPid())
                exitProcess(1)
            }
        }
    }
}
