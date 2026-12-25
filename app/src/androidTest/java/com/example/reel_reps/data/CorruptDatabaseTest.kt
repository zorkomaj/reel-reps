package com.example.reel_reps.data

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.db.MetaEntity
import java.io.File
import java.io.RandomAccessFile
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val TEST_DB = "corrupt-test.db"
private const val PAGE_BYTES = 4096

/** A database file that SQLite cannot read, opened the way the app opens its own. */
@RunWith(AndroidJUnit4::class)
class CorruptDatabaseTest {
    private val file: File = targetContext().getDatabasePath(TEST_DB)
    private val opened = mutableListOf<AppContainer>()

    @Before
    fun startClean() {
        removeFiles()
        file.parentFile!!.mkdirs()
    }

    @After
    fun cleanUp() {
        opened.forEach { it.database.close() }
        removeFiles()
    }

    /** Whatever begins with the test's own name. */
    private fun removeFiles() = files().forEach { it.delete() }

    private fun files(): List<File> = file.parentFile!!.listFiles().orEmpty().filter { it.name.startsWith(TEST_DB) }

    /** Without the files beside them. */
    private fun setAside(): List<File> = files().filter { it.name.matches(Regex("""corrupt-test\.db\.corrupt-\d+""")) }

    /** What a new start of the app opens. */
    private fun launch(): AppContainer = testContainer(TEST_DB).also { opened += it }

    private suspend fun assertUsable(container: AppContainer) {
        container.librarySeeder.seed()
        assertTrue("the library", container.database.exerciseDao().all().isNotEmpty())
        val workoutId = container.workouts.start(null, "Test", NOW)
        assertEquals(workoutId, container.workouts.observeInProgress().first()!!.workout.id)
    }

    private fun garbage(bytes: Int) = Random(1).nextBytes(bytes)

    @Test
    fun aFileOfGarbageIsSetAsideAndTheAppStartsEmpty() = runTest {
        val garbage = garbage(5 * PAGE_BYTES)
        file.writeBytes(garbage)

        assertUsable(launch())

        assertArrayEquals(garbage, setAside().single().readBytes())
    }

    /** Written by hand, because SQLite clears away what it cannot use beside a file of garbage. */
    @Test
    fun theFilesBesideItGoWithIt() {
        val suffixes = listOf("", "-wal", "-shm", "-journal")
        for (suffix in suffixes) File(file.path + suffix).writeText("content$suffix")

        launch().corruptFiles.setAside()

        val target = setAside().single().path
        for (suffix in suffixes) {
            assertEquals("content$suffix", File(target + suffix).readText())
            assertFalse(suffix, File(file.path + suffix).exists())
        }
    }

    @Test
    fun aSecondCorruptFileLeavesTheFirstOneAlone() = runTest {
        val garbage = listOf(garbage(PAGE_BYTES), garbage(2 * PAGE_BYTES))
        for (bytes in garbage) {
            file.writeBytes(bytes)
            launch().apply {
                assertUsable(this)
                database.close()
            }
        }
        assertEquals(garbage.map { it.toList() }.toSet(), setAside().map { it.readBytes().toList() }.toSet())
    }

    @Test
    fun theOwnerIsToldOnceHoweverOftenTheAppStartsBefore() = runTest {
        file.writeBytes(garbage(PAGE_BYTES))
        val first = launch()
        assertFalse(first.corruptFiles.tellOwner.value)
        assertUsable(first)
        assertTrue(first.corruptFiles.tellOwner.value)

        val second = launch().corruptFiles
        second.lookBack()
        assertTrue(second.tellOwner.value)
        second.told()
        assertFalse(second.tellOwner.value)

        val third = launch().corruptFiles
        third.lookBack()
        assertFalse(third.tellOwner.value)
        assertEquals(1, setAside().size)
    }

    /** SQLite notices only when it reads the damaged part, long after the file was opened. */
    @Test
    fun damageFoundLaterIsSetAsideTooAndTheNextLaunchWorks() = runTest {
        launch().apply {
            librarySeeder.seed()
            database.close()
        }
        val damagedFrom = file.length() / 2 / PAGE_BYTES * PAGE_BYTES
        RandomAccessFile(file, "rw").use {
            it.seek(damagedFrom)
            it.write(garbage((file.length() - damagedFrom).toInt()))
        }
        val damaged = file.readBytes()

        val broken = launch()
        broken.database.metaDao().get("any") // opens, and reads what is whole
        assertEquals(emptyList<File>(), setAside())
        try {
            broken.database.exerciseDao().all()
            throw AssertionError("nothing was damaged")
        } catch (_: SQLiteException) {
        }

        assertArrayEquals(damaged, setAside().single().readBytes())
        assertUsable(launch())
        assertEquals(1, setAside().size)
    }

    @Test
    fun aSoundFileStaysWhereItIs() = runTest {
        launch().apply {
            database.metaDao().put(MetaEntity("any", "kept"))
            database.close()
        }
        val next = launch()
        assertEquals("kept", next.database.metaDao().get("any"))
        next.corruptFiles.lookBack()
        assertFalse(next.corruptFiles.tellOwner.value)
        assertEquals(emptyList<File>(), setAside())
    }
}
