package com.example.reel_reps.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Serializable
    private data class Sample(val name: String, val weightKg: Double, val note: String? = null)

    @Test
    fun coreModuleRuns() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun serializationRoundTrips() {
        val sample = Sample("squat", 47.5)
        val text = Json.encodeToString(sample)
        assertEquals("""{"name":"squat","weightKg":47.5}""", text)
        assertEquals(sample, Json.decodeFromString<Sample>(text))
    }
}
