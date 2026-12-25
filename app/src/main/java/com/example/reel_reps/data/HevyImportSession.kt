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
    ) : ImportState {
        val nothingNew: Boolean get() = preview.workouts == preview.alreadyImported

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
 * import that has begun goes on when the page is left, and is found again when it is opened. Until
 * then everything is only in memory. [preview] and [import] are those of [HevyImporter].
 */
class HevyImportSession(
    private val scope: CoroutineScope,
    private val preview: suspend (String, ZoneId, Map<String, Resolution>) -> ImportPreview,
    private val import: suspend (String, ZoneId, Map<String, Resolution>) -> ImportResult,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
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
        ImportState.Idle(NOT_CHECKED)
    }

    /** Says what [title] means, or with null that the importer's own match counts again. */
    fun answer(title: String, answer: Resolution?) {
        val before = _state.value as? ImportState.Choosing ?: return
        val answers = if (answer == null) before.answers - title else before.answers + (title to answer)
        val checking = before.copy(answers = answers, checking = true, problem = null)
        if (!_state.compareAndSet(before, checking)) return
        scope.launch { _state.compareAndSet(checking, checked(checking)) }
    }

    private suspend fun checked(asked: ImportState.Choosing): ImportState = try {
        asked.copy(preview = preview(asked.text, asked.zone, asked.answers), checking = false)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onError(e)
        ImportState.Idle(NOT_CHECKED)
    }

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
                chosen.copy(problem = "Could not import. Nothing was changed.")
            }
        }
    }

    /** Forgets the file and the result, unless an import is running. */
    fun leave() = _state.update { it as? ImportState.Importing ?: ImportState.Idle() }

    private companion object {
        const val NOT_CHECKED = "This file could not be checked."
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
