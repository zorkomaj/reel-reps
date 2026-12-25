package com.example.reel_reps.data

import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.MeasurementEntity
import kotlinx.coroutines.flow.Flow

class MeasurementRepository(db: AppDatabase) {
    private val dao = db.measurementDao()

    /** Newest first. */
    fun observe(metric: String): Flow<List<MeasurementEntity>> = dao.observe(metric)

    /** Of every metric, newest first. */
    fun observeAll(): Flow<List<MeasurementEntity>> = dao.observeAll()

    /** There is one value per metric and time; a second one replaces it. */
    suspend fun upsert(atMs: Long, metric: String, value: Double) = dao.upsert(atMs, metric, value)

    suspend fun delete(id: Long) = dao.delete(id)
}
