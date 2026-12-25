package com.example.reel_reps.data.game

import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MetaEntity

/**
 * The sets of the workout in progress that are never cast, whatever happens to them later: they were
 * ticked before the game began on this phone, or came ticked and without a cast out of a backup. They are
 * remembered by id and not by time, so the phone's clock has no say in it, and no id is ever given twice.
 */
internal class OldTicks(db: AppDatabase) {
    private val game = db.gameDao()
    private val meta = db.metaDao()

    /** Null until [remember] was called for the first time, which is when the game begins. */
    suspend fun ids(): Set<Long>? =
        meta.get(GameMeta.OLD_TICKS)?.split(SEPARATOR)?.mapNotNull { it.toLongOrNull() }?.toSet()

    /** Takes what is ticked and has no cast now, warm-ups included, in place of what was remembered before. */
    suspend fun remember(exceptSetId: Long? = null): Set<Long> {
        val ids = game.tickedWithoutCast().filter { it != exceptSetId }
        meta.put(MetaEntity(GameMeta.OLD_TICKS, ids.joinToString(SEPARATOR)))
        return ids.toSet()
    }

    private companion object {
        const val SEPARATOR = ","
    }
}
