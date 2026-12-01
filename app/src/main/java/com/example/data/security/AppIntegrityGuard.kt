package com.example.data.security

import android.app.Activity
import android.view.WindowManager
import com.example.BuildConfig

object AppIntegrityGuard {
    private const val FREE_ATTEMPTS = 5
    private const val BASE_LOCKOUT_MS = 15_000L
    private const val MAX_LOCKOUT_MS = 120_000L

    @Volatile
    private var failedAttempts: Int = 0

    @Volatile
    private var lockedUntilElapsedMs: Long = 0L

    fun applyPrivacyWindowFlag(activity: Activity) {
        if (!BuildConfig.DEBUG) {
            activity.window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
    }

    fun remainingCooldownMs(nowMs: Long = System.currentTimeMillis()): Long {
        val remaining = lockedUntilElapsedMs - nowMs
        return if (remaining > 0L) remaining else 0L
    }

    fun recordFailedPinAttempt(nowMs: Long = System.currentTimeMillis()): Long {
        failedAttempts += 1
        if (failedAttempts < FREE_ATTEMPTS) {
            return 0L
        }
        val exponent = (failedAttempts - FREE_ATTEMPTS).coerceAtMost(3)
        val cooldown = (BASE_LOCKOUT_MS shl exponent).coerceAtMost(MAX_LOCKOUT_MS)
        lockedUntilElapsedMs = nowMs + cooldown
        return cooldown
    }

    fun resetPinRateLimit() {
        failedAttempts = 0
        lockedUntilElapsedMs = 0L
    }
}
