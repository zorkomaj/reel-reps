package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.library.LibraryExercise
import com.example.reel_reps.core.library.LibraryJson
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.MetaEntity
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Copies the bundled exercise library into the database whenever the bundled file has changed. */
class LibrarySeeder(private val db: AppDatabase, private val readAsset: () -> ByteArray) {
    /** Leaves custom exercises alone, and keeps what the user set on library ones. */
    suspend fun seed() = withContext(Dispatchers.IO) {
        val bytes = readAsset()
        val stamp = stampOf(bytes)
        if (db.metaDao().get(VERSION_KEY) == stamp) return@withContext

        val library = LibraryJson.decodeLibrary(bytes.decodeToString())
        db.withTransaction {
            val inserted = db.exerciseDao().insertOrIgnore(library.map { it.toEntity() })
            library.zip(inserted)
                .filter { (_, rowId) -> rowId == -1L }
                .forEach { (exercise, _) -> update(exercise) }
            db.metaDao().put(MetaEntity(VERSION_KEY, stamp))
        }
    }

    private suspend fun update(exercise: LibraryExercise) = db.exerciseDao().updateLibraryFields(
        id = exercise.id,
        name = exercise.name,
        group = exercise.group,
        equipment = exercise.equipment,
        kind = exercise.kind,
        instructions = exercise.instructions,
    )

    private fun LibraryExercise.toEntity() = ExerciseEntity(
        id = id,
        name = name,
        grp = group,
        equipment = equipment,
        kind = kind,
        instructions = instructions,
    )

    @OptIn(ExperimentalStdlibApi::class)
    private fun stampOf(bytes: ByteArray): String =
        "${bytes.size}-${MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()}"

    private companion object {
        const val VERSION_KEY = "library_version"
    }
}
