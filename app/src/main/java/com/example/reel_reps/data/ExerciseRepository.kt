package com.example.reel_reps.data

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseChoice
import com.example.reel_reps.data.db.ExerciseEntity
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class ExerciseRepository(db: AppDatabase) {
    private val dao = db.exerciseDao()

    /** Exercises whose name contains [query], by name, without the archived ones. */
    fun observe(query: String, group: MuscleGroup?): Flow<List<ExerciseEntity>> {
        val wanted = query.trim()
        // Matched here because SQLite's LIKE ignores case for ASCII only and treats % and _ specially.
        return dao.observeActive(group)
            .map { all -> all.filter { it.name.contains(wanted, ignoreCase = true) } }
            .flowOn(Dispatchers.Default)
    }

    /** Every exercise to choose from: the latest used first, then the never used ones by name. */
    fun observeByLastUse(): Flow<List<ExerciseChoice>> = dao.observeByLastUse()

    suspend fun get(id: String): ExerciseEntity? = dao.get(id)

    suspend fun createCustom(name: String, group: MuscleGroup, kind: SetKind): String {
        val id = "custom_${UUID.randomUUID()}"
        dao.insertOrIgnore(listOf(ExerciseEntity(id, name, group, equipment = null, kind, isCustom = true)))
        return id
    }

    /** Both or neither. */
    suspend fun setSettings(id: String, restSec: Int, note: String) = dao.setSettings(id, restSec, note)

    suspend fun setSettingsNote(id: String, note: String) = dao.setSettingsNote(id, note)

    suspend fun setRestSec(id: String, seconds: Int) = dao.setRestSec(id, seconds)
}
