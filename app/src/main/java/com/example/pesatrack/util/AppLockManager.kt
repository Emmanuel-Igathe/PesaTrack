package com.example.pesatrack.util

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps PesaTrack locked until the user signs in with their password.
 *
 * - "Unlocked" is kept in memory only (never saved), so every fresh start of the app is locked.
 * - If the app stays in the background longer than [LOCK_AFTER_MS], it locks again.
 */
object AppLockManager : DefaultLifecycleObserver {

    /** How long PesaTrack may stay in the background before it locks: 1 minute. */
    private const val LOCK_AFTER_MS = 60_000L

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    /** When the app left the screen. 0 = it is on screen now. */
    private var wentToBackgroundAt = 0L

    /** Call once, from PesaTrackApp.onCreate(). */
    fun init() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lock() {
        _isUnlocked.value = false
    }

    /** The app left the screen: Home button, switched app, or screen turned off. */
    override fun onStop(owner: LifecycleOwner) {
        wentToBackgroundAt = SystemClock.elapsedRealtime()
    }

    /** The app is back on screen: lock it if it was away too long. */
    override fun onStart(owner: LifecycleOwner) {
        if (wentToBackgroundAt != 0L &&
            SystemClock.elapsedRealtime() - wentToBackgroundAt >= LOCK_AFTER_MS
        ) {
            lock()
        }
        wentToBackgroundAt = 0L
    }
}
