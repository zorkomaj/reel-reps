package com.example.reel_reps.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** `Thu 24 Dec`. */
internal fun dateText(date: LocalDate): String = FORMAT.format(date)

/** The current date. It changes at midnight, and when the screen is shown again on another day. */
@Composable
internal fun todayText(): String {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val text by produceState(dateText(LocalDate.now()), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = ZonedDateTime.now()
                value = dateText(now.toLocalDate())
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(Duration.between(now, midnight).toMillis() + 1)
            }
        }
    }
    return text
}
