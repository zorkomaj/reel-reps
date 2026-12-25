package com.example.reel_reps.data

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.RosterJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The bundled roster, read once and kept. [readAsset] is given a path such as `roster/river.json`. */
class RosterAssets(private val readAsset: (String) -> ByteArray) {
    private val lock = Mutex()

    @Volatile
    private var kept: Roster? = null

    suspend fun roster(): Roster = kept ?: lock.withLock { kept ?: read().also { kept = it } }

    private suspend fun read(): Roster = withContext(Dispatchers.IO) {
        Roster(Water.entries.flatMap { RosterJson.decode(readAsset("roster/${it.name.lowercase()}.json").decodeToString()) })
    }
}
