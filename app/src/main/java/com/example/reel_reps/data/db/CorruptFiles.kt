package com.example.reel_reps.data.db

import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * What happens when SQLite finds the database [file] corrupt. The library would delete it. Here it is
 * set aside in its own folder as `<name>.corrupt-<time>`, and an empty one takes its place: at once if
 * the file could not even be opened, else at the next launch.
 */
class CorruptFiles(file: () -> File) {
    private val file by lazy(file)

    /** Beside the files that were set aside, for as long as the owner has not been told. */
    private val untold by lazy { File("${this.file.path}.corrupt-untold") }
    private val _tellOwner = MutableStateFlow(false)

    /** Whether to say that the data was set aside. */
    val tellOwner: StateFlow<Boolean> = _tellOwner.asStateFlow()

    val openHelperFactory = SupportSQLiteOpenHelper.Factory { room ->
        FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration(
                room.context,
                room.name,
                SettingAside(room.callback),
                room.useNoBackupDirectory,
                allowDataLossOnRecovery = false, // it would delete the file as well
            ),
        )
    }

    /** Finds out whether an earlier launch has left something to tell. */
    suspend fun lookBack() = withContext(Dispatchers.IO) { if (untold.exists()) _tellOwner.value = true }

    suspend fun told() {
        _tellOwner.value = false
        withContext(Dispatchers.IO) { untold.delete() }
    }

    @Synchronized
    internal fun setAside() {
        if (!file.exists()) return // done already, for another thread
        untold.createNewFile()
        val target = generateSequence(System.currentTimeMillis()) { it + 1 }
            .map { "${file.path}.corrupt-$it" }
            .first { !File(it).exists() }
        // The file itself goes last: cut short before that, the next launch finds it corrupt again.
        for (suffix in listOf("-wal", "-shm", "-journal", "")) {
            val from = File(file.path + suffix)
            if (from.exists()) Files.move(from.toPath(), File(target + suffix).toPath())
        }
        _tellOwner.value = true
    }

    /** Room's own [callback], but for the corruption, which Room leaves to the library. */
    private inner class SettingAside(private val callback: SupportSQLiteOpenHelper.Callback) :
        SupportSQLiteOpenHelper.Callback(callback.version) {
        override fun onConfigure(db: SupportSQLiteDatabase) = callback.onConfigure(db)
        override fun onCreate(db: SupportSQLiteDatabase) = callback.onCreate(db)
        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
            callback.onUpgrade(db, oldVersion, newVersion)
        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
            callback.onDowngrade(db, oldVersion, newVersion)
        override fun onOpen(db: SupportSQLiteDatabase) = callback.onOpen(db)

        /** Not passed on to [callback], and never to the super class: both delete the file. */
        override fun onCorruption(db: SupportSQLiteDatabase) {
            Log.e("ReelReps", "The database is corrupt, setting it aside")
            if (db.isOpen) db.close()
            setAside()
        }
    }
}
