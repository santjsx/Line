package com.aura.phone.ui.poster

import androidx.lifecycle.SavedStateHandle
import com.aura.phone.core.poster.PosterError
import com.aura.phone.core.poster.PosterErrorReason
import com.aura.phone.core.poster.PosterRepository
import com.aura.phone.core.poster.PosterSaveResult
import com.aura.phone.core.poster.model.PosterPresets
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.every
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PosterStudioViewModelTest {
    @Test
    fun restoringDefaultDeletesOnlyTheContactPosterAndCanRetryAfterFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = mockk<PosterRepository>()
            coEvery { repo.deletePosterByAssociation("Ada", 42L, "lookup/42") } returnsMany listOf(false, true)
            every { repo.resolvePoster(null) } returns flowOf(PosterPresets.VICE_CITY.poster)
            val handle = SavedStateHandle()
            val studio = PosterStudioViewModel(handle)
            studio.open("session", repo, "Ada", PosterPresets.VICE_CITY.poster, 42L, "lookup/42")
            runCurrent()

            val custom = studio.state.value.draft!!.copy(nameY = 0.82f, presetId = "custom")
            studio.edit(custom)
            studio.restoreDefault()
            runCurrent()
            assertFalse(studio.state.value.finished)
            assertNotNull(studio.state.value.error)
            assertFalse(studio.state.value.busy)

            assertEquals(custom, studio.state.value.draft)
            studio.restoreDefault()
            runCurrent()
            assertFalse(studio.state.value.finished)
            assertTrue(studio.state.value.usingDefault)
            assertFalse(studio.state.value.canUndo)
            assertFalse(studio.state.value.hasUnsavedChanges)
            assertEquals("vice_city", studio.state.value.draft?.presetId)
            assertEquals("Ada", studio.state.value.draft?.contactLookupKey)
            assertEquals(42L, studio.state.value.draft?.contactId)
            val reopened = PosterStudioViewModel(handle)
            reopened.open("session", repo, "Ada", null, 42L, "lookup/42")
            runCurrent()
            reopened.close(save = true)
            runCurrent()
            assertTrue(reopened.state.value.finished)
            coVerify(exactly = 2) { repo.deletePosterByAssociation("Ada", 42L, "lookup/42") }
            coVerify(exactly = 0) { repo.savePosterDetailed(any()) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun continuousEditsUndoTogetherAndDraftSurvivesFailedSaveAndRecreation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val saved = SavedStateHandle()
            val repo = mockk<PosterRepository>(relaxed = true)
            val seed = PosterPresets.VICE_CITY.poster
            val first = PosterStudioViewModel(saved)
            first.open("session", repo, "Ada", seed)
            runCurrent()
            val initial = requireNotNull(first.state.value.draft)
            assertFalse(first.state.value.hasUnsavedChanges)

            first.edit(initial.copy(nameY = 0.6f), continuous = true)
            first.edit(initial.copy(nameY = 0.8f), continuous = true)
            first.finishGesture()
            assertTrue(first.state.value.hasUnsavedChanges)

            first.undo()
            assertEquals(initial, first.state.value.draft)
            assertFalse(first.state.value.canUndo)
            assertFalse(first.state.value.hasUnsavedChanges)

            first.redo()
            val edited = initial.copy(nameY = 0.8f)
            assertEquals(edited, first.state.value.draft)
            assertTrue(first.state.value.hasUnsavedChanges)

            val restored = PosterStudioViewModel(saved)
            restored.open("session", repo, "Ada", null)
            runCurrent()
            assertEquals(edited, restored.state.value.draft)
            assertTrue(restored.state.value.hasUnsavedChanges)

            val expectedSavedPayload = edited.copy(version = 4)
            coEvery { repo.savePosterDetailed(expectedSavedPayload) } returnsMany listOf(
                PosterSaveResult.Failure(
                    PosterError(PosterErrorReason.PERSISTENCE_FAILED, "Couldn't save the poster. Try again.")
                ),
                PosterSaveResult.Success(expectedSavedPayload.copy(revision = 2L))
            )

            restored.close(true)
            runCurrent()
            assertEquals(edited, restored.state.value.draft)
            assertNotNull(restored.state.value.error)
            assertFalse(restored.state.value.finished)

            restored.close(true)
            runCurrent()
            assertTrue(restored.state.value.finished)
            assertFalse(restored.state.value.hasUnsavedChanges)
            coVerify(exactly = 2) { repo.savePosterDetailed(expectedSavedPayload) }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
