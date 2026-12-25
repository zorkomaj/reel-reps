package com.example.reel_reps.rest

/** The alarm clock, without a phone behind it. */
class FakeRestAlarms : RestAlarms {
    @Volatile
    var atMs: Long? = null

    override fun schedule(atMs: Long) {
        this.atMs = atMs
    }

    override fun cancel() {
        atMs = null
    }
}

/** What would be in the notification shade. */
class FakeRestNotifier : RestNotifier {
    @Volatile
    override var allowed = true

    /** The end time and how long it is until then. */
    @Volatile
    var countdown: Pair<Long, Long>? = null

    @Volatile
    var over = false

    override fun showCountdown(endsAtMs: Long, durationMs: Long) {
        over = false
        countdown = if (allowed) endsAtMs to durationMs else null
    }

    override fun showOver() {
        countdown = null
        over = allowed
    }

    override fun cancelCountdown() {
        countdown = null
    }

    override fun cancelAll() {
        countdown = null
        over = false
    }
}
