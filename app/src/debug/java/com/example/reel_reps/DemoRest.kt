package com.example.reel_reps

import com.example.reel_reps.rest.RestAlarms
import com.example.reel_reps.rest.RestNotifier

// The app has one alarm and one set of notifications, and they belong to the owner's own rest. A
// demo's rest stays inside the app.

internal object NoRestAlarms : RestAlarms {
    override fun schedule(atMs: Long) = Unit
    override fun cancel() = Unit
}

internal object NoRestNotifier : RestNotifier {
    /** There is nothing to ask the owner for. */
    override val allowed = true
    override fun showCountdown(endsAtMs: Long, durationMs: Long) = Unit
    override fun showOver() = Unit
    override fun cancelCountdown() = Unit
    override fun cancelAll() = Unit
}
