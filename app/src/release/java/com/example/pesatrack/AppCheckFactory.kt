package com.example.pesatrack

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * RELEASE builds only (this file lives in src/release).
 * Google Play Integrity proves requests come from the genuine PesaTrack app installed from Play.
 */
object AppCheckFactory {
    fun get(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
}
