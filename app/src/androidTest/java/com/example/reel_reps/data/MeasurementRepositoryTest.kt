package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MeasurementRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var measurements: MeasurementRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        measurements = MeasurementRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun upsertReplacesTheValueOfTheSameTimeAndMetric() = runTest {
        measurements.upsert(NOW, "weight", 80.0)
        measurements.upsert(NOW + DAY_MS, "weight", 79.5)
        measurements.upsert(NOW, "waist", 85.0)
        measurements.upsert(NOW, "weight", 81.0)

        val weights = measurements.observe("weight").first()
        assertEquals(listOf(79.5, 81.0), weights.map { it.value })
        assertEquals(listOf(85.0), measurements.observe("waist").first().map { it.value })

        measurements.delete(weights.first().id)
        assertEquals(listOf(81.0), measurements.observe("weight").first().map { it.value })
    }

    @Test
    fun observeAllShowsEveryMetricNewestFirst() = runTest {
        measurements.upsert(NOW, "waist_cm", 85.0)
        measurements.upsert(NOW + DAY_MS, "fat_percent", 17.0)
        measurements.upsert(NOW, "weight_kg", 80.0)

        assertEquals(listOf(17.0, 80.0, 85.0), measurements.observeAll().first().map { it.value })
    }
}
