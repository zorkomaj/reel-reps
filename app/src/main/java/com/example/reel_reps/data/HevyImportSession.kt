package com.example.reel_reps.data

import com.example.reel_reps.core.hevy.HevyCsvException
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ImportState {
    /** No file. [problem] is what was wrong with the last one. */
    data class Idle(val problem: String? = null) : ImportState

    /** Not a data class: a second file being read is not the first one. */
    class Reading : ImportState

    /** The owner says what the unknown titles mean. Nothing has been written. */
    data class Choosing(
        val text: String,
        val zone: ZoneId,
        /** Before any answer: it says which titles need one. */
        val first: ImportPreview,
        val answers: Map<String, Resolution> = emptyMap(),
        /** With [answers], once [checking] is over. */
        val preview: ImportPreview = first,
        val checking: Boolean = false,
        val problem: String? = null,
        /** The answers that [preview] was made with. */
        val checked: Map<String, Resolution> = emptyMap(),
        /** The app's workouts and exercises may have changed since [first] was made. */
        val outdated: Boolean = false,
    ) : ImportState {
        val nothingNew: Boolean get() = preview.workouts == preview.alreadyImported

        /** Every title that needs an answer or needed one. */
        val openTitles: List<String> get() = (first.unmatchedTitles + preview.unmatchedTitles).distinct()

        val canImport: Boolean get() = !checking && preview.unmatchedTitles.isEmpty() && !nothingNew

        /** Not for a name that an exercise already has: the two could not be told apart. */
        fun canCreate(title: String): Boolean = title.isNotBlank() &&
            first.matches.none { it.title == title && it.exerciseName.equals(title, ignoreCase = true) }
    }

    data class Importing(val from: Choosing) : ImportState

    data class Done(val result: ImportResult) : ImportState
}

/**
 * One import from the picked file to its result. It lives in [scope], which outlives the page: an
 * import that has begun goes on when the page is left, and the file and the answers stay until they
 * are imported or another file is picked. Until then everything is only in memory. [preview] and
 * [import] are those of [HevyImporter]. [prepare] is awaited before a file is first looked at.
 */
class HevyImportSession(
    private val scope: CoroutineScope,
    private val preview: suspend (String, ZoneId, Map<String, Resolution>) -> ImportPreview,
    private val import: suspend (String, ZoneId, Map<String, Resolution>) -> ImportResult,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val prepare: suspend () -> Unit = {},
    private val onError: (Exception) -> Unit = {},
) {
    private val _state = MutableStateFlow<ImportState>(ImportState.Idle())
    val state: StateFlow<ImportState> = _state.asStateFlow()

    // Each step ends with compareAndSet: if something else has happened since, its outcome is dropped.

    fun open(read: suspend () -> String) {
        val reading = ImportState.Reading()
        if (_state.getAndUpdate { it as? ImportState.Importing ?: reading } is ImportState.Importing) return
        scope.launch { _state.compareAndSet(reading, opened(read)) }
    }

    private suspend fun opened(read: suspend () -> String): ImportState = try {
        val text = read()
        val zone = zone()
        prepare()
        val first = preview(text, zone, emptyMap())
        if (first.workouts == 0) {
            ImportState.Idle("There are no workouts in this file.")
        } else {
            ImportState.Choosing(text, zone, first)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: UnreadableFileException) {
        ImportState.Idle(e.message)
    } catch (e: HevyCsvException) {
        ImportState.Idle(refusal(e, "workouts"))
    } catch (e: Exception) {
        onError(e)
        ImportState.Idle("This file could not be checked.")
    } catch (_: OutOfMemoryError) {
        ImportState.Idle(TOO_LARGE)
    }

    /** [problem] kept a file from being picked. The one that is open stays. */
    fun refuse(problem: String) = _state.update {
        when (it) {
            is ImportState.Importing -> it
            // While an answer is being checked, its outcome would be dropped.
            is ImportState.Choosing -> if (it.checking) it else it.copy(problem = problem)
            else -> ImportState.Idle(problem)
        }
    }

    /** Says what [title] means, or with null that the importer's own match counts again. */
    fun answer(title: String, answer: Resolution?) = check {
        it.copy(answers = if (answer == null) it.answers - title else it.answers + (title to answer), problem = null)
    }

    /** For a page that opens: workouts and exercises can have changed since it was left. */
    fun recheck() = check { it.copy(outdated = true) }

    private fun check(change: (ImportState.Choosing) -> ImportState.Choosing) {
        while (true) {
            val before = _state.value as? ImportState.Choosing ?: return
            val checking = change(before).copy(checking = true)
            // Another change or its preview can come in between. This one is then added to that.
            if (!_state.compareAndSet(before, checking)) continue
            scope.launch { _state.compareAndSet(checking, checked(checking)) }
            return
        }
    }

    private suspend fun checked(asked: ImportState.Choosing): ImportState = try {
        val first = if (asked.outdated) preview(asked.text, asked.zone, emptyMap()) else asked.first
        val preview = if (asked.answers.isEmpty()) first else preview(asked.text, asked.zone, asked.answers)
        asked.copy(first = first, preview = preview, checking = false, checked = asked.answers, outdated = false)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onError(e)
        asked.takenBack()
    } catch (_: OutOfMemoryError) {
        asked.takenBack()
    }

    /** Back to what the preview shows, so that nothing unchecked is imported. */
    private fun ImportState.Choosing.takenBack() = copy(
        answers = checked,
        checking = false,
        problem = if (answers == checked) {
            "This file could not be checked again. What it says here may be out of date."
        } else {
            "Your last answer could not be checked. Please give it again."
        },
    )

    /** Only from [ImportState.Choosing], so that the second tap of a double tap finds nothing to start. */
    fun import() {
        val chosen = _state.value as? ImportState.Choosing ?: return
        val importing = ImportState.Importing(chosen)
        if (!chosen.canImport || !_state.compareAndSet(chosen, importing)) return
        scope.launch {
            _state.value = try {
                ImportState.Done(import(chosen.text, chosen.zone, chosen.answers))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // True whatever has failed: the importer reads first, then writes in one transaction.
                onError(e)
                chosen.copy(problem = NOT_IMPORTED)
            } catch (_: OutOfMemoryError) {
                chosen.copy(problem = NOT_IMPORTED)
            }
        }
    }

    /** For when the exercises that the answers name may be gone. An import that has begun checks them itself. */
    fun forget() = _state.update { it as? ImportState.Importing ?: ImportState.Idle() }

    /** Forgets a result or a problem that has been read. */
    fun leave() = _state.update { if (it is ImportState.Done || it is ImportState.Idle) ImportState.Idle() else it }

    private companion object {
        const val NOT_IMPORTED = "Could not import. Nothing was changed."
    }
}

/** Longer messages hold a piece of the file that is not what it should be. */
private const val MAX_DETAIL = 160

/** Why Hevy's export of [what] cannot be read, in a sentence. */
internal fun refusal(e: HevyCsvException, what: String): String {
    val message = e.message.orEmpty().let { if (it.length > MAX_DETAIL) it.take(MAX_DETAIL) + "…" else it }
    val column = message.substringAfter("missing column: ", missingDelimiterValue = "")
    return if (column.isEmpty()) {
        "This file has a problem on $message."
    } else {
        "This is not a $what export from Hevy: it has no column \"$column\"."
    }
}
