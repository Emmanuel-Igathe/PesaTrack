package com.example.pesatrack

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * DEBUG builds only (this file lives in src/debug).
 * Uses a debug token printed in Logcat, which you register in
 * Firebase Console → App Check → Apps → Manage debug tokens.
 */
object AppCheckFactory {
    fun get(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
}
