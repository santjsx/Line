package com.aura.phone.ui.poster

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.phone.core.poster.ContactPosterQuery
import com.aura.phone.core.poster.PosterPhotoImportResult
import com.aura.phone.core.poster.PosterRepository
import com.aura.phone.core.poster.PosterSaveResult
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.poster.model.PosterBackground
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

internal data class StudioState(
    val session: String = "",
    val draft: ContactPoster? = null,
    val baseline: ContactPoster? = null,
    val hasUnsavedChanges: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val usingDefault: Boolean = false,
    val finished: Boolean = false
)

internal class PosterStudioViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val mutable = MutableStateFlow(StudioState())
    val state = mutable.asStateFlow()
    private val undo = ArrayDeque<ContactPoster>()
    private val redo = ArrayDeque<ContactPoster>()
    private var gestureStart: ContactPoster? = null
    private var job: Job? = null
    private lateinit var repository: PosterRepository
    private var contactKey: String? = null
    private var contactId: Long? = null
    private var contactLookupUri: String? = null
    private var associatedNumbers: List<String> = emptyList()

    fun open(
        session: String,
        repo: PosterRepository,
        key: String?,
        initial: ContactPoster?,
        contactId: Long? = null,
        contactLookupUri: String? = null,
        associatedNumbers: List<String> = emptyList()
    ) {
        if (mutable.value.session == session) return
        job?.cancel()
        repository = repo
        contactKey = key?.takeIf { it.isNotBlank() }
        this.contactId = contactId
        this.contactLookupUri = contactLookupUri
        this.associatedNumbers = associatedNumbers
        undo.clear()
        redo.clear()
        gestureStart = null
        mutable.value = StudioState(session = session)
        val restoredDraft = if (saved.get<String>("session") == session) saved.get<ContactPoster>("draft") else null
        val restoredBaseline = if (saved.get<String>("session") == session) saved.get<ContactPoster>("baseline") else null
        if (restoredDraft == null) saved["imports"] = arrayListOf<String>()
        saved["session"] = session
        job = viewModelScope.launch {
            val loaded = restoredDraft ?: initial ?: if (contactId != null || !contactLookupUri.isNullOrBlank()) {
                // Match the same contact associations used when removing a poster.
                repo.observeCallPoster(ContactPosterQuery(
                    lookupKey = contactKey, lookupUri = contactLookupUri, contactId = contactId, isSavedContact = true
                )).first() ?: repo.resolvePoster(null).first()
            } else {
                repo.resolvePoster(contactKey).first()
            }
            val inherited = restoredDraft?.let { saved.get<Boolean>("usingDefault") }
                ?: ((contactKey != null || contactId != null || !contactLookupUri.isNullOrBlank()) &&
                    loaded.contactLookupKey.isNullOrBlank() && loaded.contactId == null && loaded.contactLookupUri.isNullOrBlank())
            saved["usingDefault"] = inherited
            mutable.value = mutable.value.copy(usingDefault = inherited)
            val id = if (inherited && restoredDraft == null) UUID.randomUUID().toString() else loaded.id
            val normalizedDraft = loaded.copy(
                id = id,
                contactLookupKey = contactKey,
                contactId = contactId ?: loaded.contactId,
                contactLookupUri = contactLookupUri ?: loaded.contactLookupUri,
                associatedNumbers = if (associatedNumbers.isNotEmpty()) associatedNumbers else loaded.associatedNumbers
            )
            val baseline = restoredBaseline ?: normalizedDraft
            saved["baseline"] = baseline
            publish(normalizedDraft, baselineOverride = baseline)
        }
    }

    fun edit(next: ContactPoster, continuous: Boolean = false) {
        val old = mutable.value.draft ?: return
        if (mutable.value.busy || old == next) return
        if (continuous) {
            if (gestureStart == null) gestureStart = old
        } else {
            finishGesture()
            checkpoint(old)
        }
        redo.clear()
        publish(next)
    }

    private fun checkpoint(poster: ContactPoster) {
        if (undo.size >= 40) undo.removeFirst()
        undo.addLast(poster)
    }

    fun finishGesture() {
        gestureStart?.let { start ->
            val current = mutable.value.draft ?: return
            if (start != current) checkpoint(start)
            gestureStart = null
            publish(current)
        }
    }

    fun undo() {
        finishGesture()
        if (undo.isEmpty() || mutable.value.busy) return
        redo.addLast(mutable.value.draft ?: return)
        publish(undo.removeLast())
    }

    fun redo() {
        if (redo.isEmpty() || mutable.value.busy) return
        checkpoint(mutable.value.draft ?: return)
        publish(redo.removeLast())
    }

    fun dismissError() {
        mutable.value = mutable.value.copy(error = null)
    }

    private fun publish(poster: ContactPoster, baselineOverride: ContactPoster? = null) {
        saved["draft"] = poster
        val baseline = baselineOverride ?: mutable.value.baseline
        val dirty = baseline != null && !postersSemanticallyEqual(baseline, poster)
        mutable.value = mutable.value.copy(
            draft = poster,
            baseline = baseline,
            hasUnsavedChanges = dirty,
            canUndo = undo.isNotEmpty(),
            canRedo = redo.isNotEmpty(),
            error = null
        )
    }

    private fun postersSemanticallyEqual(a: ContactPoster, b: ContactPoster): Boolean =
        a.presetId == b.presetId &&
            a.background == b.background &&
            a.typography == b.typography &&
            a.orb == b.orb &&
            a.nameX == b.nameX &&
            a.nameY == b.nameY &&
            a.contrastStrength == b.contrastStrength

    fun importPhoto(uri: Uri) {
        if (mutable.value.busy) return
        mutable.value = mutable.value.copy(busy = true, error = null)
        job = viewModelScope.launch {
            when (val result = repository.importPhotoAssetDetailed(uri)) {
                is PosterPhotoImportResult.Failure -> {
                    mutable.value = mutable.value.copy(busy = false, error = result.error.userMessage)
                }
                is PosterPhotoImportResult.Success -> {
                    mutable.value = mutable.value.copy(busy = false)
                    val imports = saved.get<ArrayList<String>>("imports").orEmpty()
                    saved["imports"] = ArrayList(imports + result.localFilePath)
                    val current = mutable.value.draft ?: return@launch
                    edit(
                        current.copy(
                            presetId = "custom",
                            background = PosterBackground.Photo(
                                localFilePath = result.localFilePath,
                                focalX = 0.5f,
                                focalY = 0.5f
                            )
                        )
                    )
                }
            }
        }
    }

    fun restoreDefault() {
        if (mutable.value.busy || mutable.value.finished || mutable.value.draft == null) return
        if (contactKey == null && contactId == null && contactLookupUri.isNullOrBlank()) return
        finishGesture()
        mutable.value = mutable.value.copy(busy = true, error = null)
        job = viewModelScope.launch {
            // Load before deleting so a read failure leaves the old poster editable.
            val inherited = try {
                val global = repository.resolvePoster(null).first()
                check(repository.deletePosterByAssociation(contactKey, contactId, contactLookupUri))
                global.copy(
                    id = UUID.randomUUID().toString(),
                    contactLookupKey = contactKey,
                    contactId = contactId,
                    contactLookupUri = contactLookupUri,
                    associatedNumbers = associatedNumbers
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(busy = false, error = "Couldn't restore the default poster. Try again.")
                return@launch
            }
            undo.clear()
            redo.clear()
            saved["baseline"] = inherited
            saved["usingDefault"] = true
            publish(inherited, baselineOverride = inherited)
            discardImports()
            mutable.value = mutable.value.copy(busy = false, usingDefault = true)
        }
    }

    private suspend fun discardImports() {
        for (path in saved.get<ArrayList<String>>("imports").orEmpty()) {
            try {
                repository.discardImport(path)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Cleanup must not strand the editor after a completed save or reset.
                android.util.Log.w("PosterStudio", "Could not discard an unused import")
            }
        }
        saved.remove<ArrayList<String>>("imports")
    }

    fun close(save: Boolean) {
        if (mutable.value.busy || mutable.value.finished) return
        finishGesture()
        val poster = mutable.value.draft
        mutable.value = mutable.value.copy(busy = true, error = null)
        job = viewModelScope.launch {
            val key = contactKey
            // Saving an untouched inherited poster must not create a contact override.
            if (save && poster != null && (!mutable.value.usingDefault || mutable.value.hasUnsavedChanges)) {
                val enriched = poster.copy(
                    contactLookupKey = key,
                    contactId = contactId ?: poster.contactId,
                    contactLookupUri = contactLookupUri ?: poster.contactLookupUri,
                    associatedNumbers = if (associatedNumbers.isNotEmpty()) associatedNumbers else poster.associatedNumbers,
                    version = 4
                )
                when (val saveResult = repository.savePosterDetailed(enriched)) {
                    is PosterSaveResult.Failure -> {
                        mutable.value = mutable.value.copy(busy = false, error = saveResult.error.userMessage)
                        return@launch
                    }
                    is PosterSaveResult.Success -> {
                        // Persist verified revision in state prior to cleanup
                        saved["baseline"] = saveResult.poster
                        mutable.value = mutable.value.copy(baseline = saveResult.poster)
                    }
                }
            }
            discardImports()
            saved.remove<ContactPoster>("draft")
            saved.remove<ContactPoster>("baseline")
            saved.remove<Boolean>("usingDefault")
            mutable.value = mutable.value.copy(finished = true, busy = false, hasUnsavedChanges = false)
        }
    }
}
