package com.hisabnest.app.cloud

import android.content.Context
import com.google.firebase.FirebaseApp

/**
 * Kit Part 11 E3: Firebase is optional at build time and runtime.
 * Without google-services.json no FirebaseApp is initialized, every
 * cloud feature becomes a silent no-op / "not configured" state and
 * the app works fully offline in guest mode. Guard EVERY Firebase
 * call with [isReady]; never crash because Firebase is absent.
 */
object FirebaseAvailability {
    fun isReady(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }
            .getOrDefault(false)
}
