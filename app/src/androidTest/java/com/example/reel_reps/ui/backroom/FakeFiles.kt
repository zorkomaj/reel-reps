package com.example.reel_reps.ui.backroom

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.Documents
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.rest.FakeRestAlarms
import com.example.reel_reps.rest.FakeRestNotifier
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.SubPage
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertFalse

/** What the app finds when it reads a document. */
enum class Look { RIGHT, DIFFERENT, UNREADABLE }

/** Documents in memory, by name. A call on the main thread fails the test. */
class FakeDocuments : Documents {
    val files = ConcurrentHashMap<String, ByteArray>()
    val opened: MutableList<String> = Collections.synchronizedList(mutableListOf())
    @Volatile var opensToWrite = true
    @Volatile var breaksOff = false
    @Volatile var deletes = true

    /** Loses the last byte of everything that is written, without an error. */
    @Volatile var shortens = false
    @Volatile var readingFails: Throwable? = null

    /** Holds only a part of what was written until the app has waited once. */
    @Volatile var takesInLater = false
    private val takenInLater = ConcurrentHashMap<String, ByteArray>()

    /** How long the app has waited, without any waiting here. */
    val pauses: MutableList<Long> = Collections.synchronizedList(mutableListOf())

    /** What the next reads find, one after the other. Without any left, a read finds what is there. */
    val looks = ConcurrentLinkedQueue<Look>()
    @Volatile var heldWrite: CountDownLatch? = null

    fun uri(name: String): Uri = Uri.parse("content://test.documents/$name")

    private fun offMain(document: Uri): String {
        check(Looper.myLooper() != Looper.getMainLooper()) { "a file was touched on the main thread" }
        return document.lastPathSegment!!
    }

    override fun openToRead(document: Uri): InputStream {
        val name = offMain(document)
        opened += "read $name"
        readingFails?.let { throw it }
        val content = files[name] ?: throw FileNotFoundException(name)
        return when (looks.poll()) {
            null, Look.RIGHT -> content.inputStream()
            Look.DIFFERENT -> content.copyOf(content.size - 1).inputStream()
            Look.UNREADABLE -> throw IOException("Offline")
        }
    }

    override fun openToWrite(document: Uri): OutputStream {
        val name = offMain(document)
        opened += "write $name"
        if (!opensToWrite) throw FileNotFoundException(name)
        heldWrite?.await()
        files[name] = ByteArray(0)
        return object : ByteArrayOutputStream() {
            override fun write(b: ByteArray, off: Int, len: Int) {
                if (breaksOff) {
                    files[name] = b.copyOf(len / 2)
                    throw IOException("No space left")
                }
                super.write(b, off, len)
            }

            override fun close() {
                if (breaksOff) return
                val content = toByteArray()
                if (takesInLater) takenInLater[name] = content
                files[name] = if (shortens || takesInLater) content.copyOf(content.size - 1) else content
            }
        }
    }

    override suspend fun pause(millis: Long) {
        pauses += millis
        files += takenInLater
    }

    fun writes() = opened.filter { it.startsWith("write") }

    override fun nameOf(document: Uri): String? = offMain(document)

    override fun sizeOf(document: Uri): Long? = files[offMain(document)]?.size?.toLong()

    override fun delete(document: Uri): Boolean = offMain(document).let { deletes && files.remove(it) != null }
}

/** Stands in for the system's picker behind the real contracts. */
class FakePicker : ActivityResultRegistryOwner {
    val asked = mutableListOf<Intent>()
    private var requestCode = 0

    override val activityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            asked += contract.createIntent(targetContext(), input)
            this@FakePicker.requestCode = requestCode
        }
    }

    /** Null means that the owner went back without picking. */
    fun answer(document: Uri?) = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val code = if (document == null) Activity.RESULT_CANCELED else Activity.RESULT_OK
        activityResultRegistry.dispatchResult(requestCode, code, document?.let { Intent().setData(it) })
    }
}

/** Counts how often the app has been told of a restore. */
class CountingContainer(
    database: String,
    documents: Documents,
    val alarms: FakeRestAlarms = FakeRestAlarms(),
    val notifier: FakeRestNotifier = FakeRestNotifier(),
) : AppContainer(targetContext(), database, alarms, notifier, documents) {
    val restores = AtomicInteger()

    override suspend fun onRestored() {
        super.onRestored()
        restores.incrementAndGet()
    }
}

/** A page that reads or writes files, in the real shell with files and picker of the test's own. */
abstract class FilePageTest : PageTest() {
    protected val documents = FakeDocuments()
    protected val picker = FakePicker()

    override fun newContainer(database: String) = CountingContainer(database, documents)

    protected val counting get() = container as CountingContainer
    protected val restores get() = counting.restores.get()

    protected fun showWithPicker(page: SubPage) = compose.setContent {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
            PixelGridProvider { PixelOverlayHost { AppShell(container, openPage = { page }) } }
        }
    }

    /** What the picker does: the file is there, and empty, before the app hears of it. */
    protected fun pickNew(name: String) {
        documents.files[name] = ByteArray(0)
        picker.answer(documents.uri(name))
    }

    protected fun text(name: String) = documents.files.getValue(name).decodeToString()

    protected fun assertNoFile(name: String) = assertFalse(documents.files.containsKey(name))
}
