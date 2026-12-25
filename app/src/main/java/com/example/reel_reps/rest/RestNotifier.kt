package com.example.reel_reps.rest

import android.content.Context

internal const val COUNTDOWN_ID = 1
internal const val OVER_ID = 2
internal const val COUNTDOWN_CHANNEL = "rest_countdown"
internal const val OVER_CHANNEL = "rest_timer"

interface RestNotifier {
    val allowed: Boolean
    fun showCountdown(endsAtMs: Long, durationMs: Long)
    fun showOver()
    fun cancelCountdown()
    fun cancelAll()
}

class AndroidRestNotifier(context: Context) : RestNotifier {
    override val allowed get() = false
    override fun showCountdown(endsAtMs: Long, durationMs: Long) = Unit
    override fun showOver() = Unit
    override fun cancelCountdown() = Unit
    override fun cancelAll() = Unit
}
