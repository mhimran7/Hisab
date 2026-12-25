package com.hisabnest.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HisabNestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        // Load SQLCipher native library before the database is first opened.
        runCatching { System.loadLibrary("sqlcipher") }
    }
}
