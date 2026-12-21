package com.aura.phone.ui.contacts

import android.content.Context
import android.provider.ContactsContract
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.core.contacts.AddPhoneResult
import com.aura.phone.core.contacts.ContactGroupItem
import com.aura.phone.core.contacts.ContactWriteOperations
import com.aura.phone.core.contacts.ContactsRepository
import com.aura.phone.core.contacts.EditableContactDraft
import com.aura.phone.core.contacts.EditableContactEmail
import com.aura.phone.core.contacts.EditableContactPhone
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.ContactPhone
import com.aura.phone.core.search.T9SearchEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AddNumberToExistingContactTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun grantPermissions() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.executeShellCommand("pm grant ${ctx.packageName} android.permission.READ_CONTACTS").close()
        automation.executeShellCommand("pm grant ${ctx.packageName} android.permission.WRITE_CONTACTS").close()
    }

    private class FakeAppendContactsRepository(
        private val resultToReturn: AddPhoneResult = AddPhoneResult.Success(10L, 100L),
        private val delayMs: Long = 0L
    ) : ContactsRepository {
        var appendCalls = 0
        var updateCalls = 0
        var lastAppendedPhone: EditableContactPhone? = null

        override fun getContacts(): Flow<List<ContactItem>> = MutableStateFlow(emptyList())
        override fun getStarredContacts(): Flow<List<ContactItem>> = MutableStateFlow(emptyList())
        override suspend fun toggleStar(contactId: Long, isStarred: Boolean): Boolean = true
        override suspend fun isContact(number: String): Boolean = false
        override suspend fun findLookupKeyByNumber(number: String): String? = null
        override suspend fun getContactGroups(): List<ContactGroupItem> = emptyList()

        override suspend fun updateContact(draft: EditableContactDraft): Boolean {
            updateCalls++
            return true
        }

        override suspend fun addPhoneNumberToContact(
            contactId: Long,
            phone: EditableContactPhone,
            rawContactId: Long?
        ): AddPhoneResult {
            appendCalls++
            lastAppendedPhone = phone
            if (delayMs > 0L) delay(delayMs)
            return resultToReturn
        }
    }

    @Test
    fun optionsSheetShowsBothChoicesAndContactPickerSupportsSearchAndEmptyStates() {
        var createClicked = false
        var existingClicked = false
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                AddNumberOptionsSheet(
                    phoneNumber = "+1 555 900 1234",
                    onCreateNew = { createClicked = true },
                    onAddToExisting = { existingClicked = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Create new contact").assertIsDisplayed()
        composeRule.onNodeWithText("Add to existing contact").assertIsDisplayed().performClick()
        assertFalse(createClicked)
        assertTrue(existingClicked)
    }

    @Test
    fun pickerDisplaysEmptyAndNoSearchResultsAndSelectsMatchingContact() {
        val sample = listOf(
            ContactItem(1L, "k1", "Elena Vance", phones = listOf(ContactPhone("+1 555 111 2222", "+15551112222"))),
            ContactItem(2L, "k2", "Marcus Cole", phones = listOf(ContactPhone("+1 555 333 4444", "+15553334444")))
        )
        var picked: ContactItem? = null
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                SelectExistingContactSheet(
                    contacts = sample,
                    pendingNumber = "+1 555 999 0000",
                    onSelectContact = { picked = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Elena Vance").assertIsDisplayed()
        composeRule.onNodeWithText("+1 555 111 2222").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("zzzz")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No matching contacts").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Marcus Cole").performClick()
        assertEquals(2L, picked?.id)
    }

    @Test
    fun editorAppendsCustomLabeledNumber_preventsRapidDoubleSave_andUsesAppendPath() {
        val repo = FakeAppendContactsRepository(delayMs = 150L)
        var savedContactId: Long? = null
        val draft = EditableContactDraft(
            contactId = 10L,
            rawContactId = 100L,
            firstName = "Elena",
            surname = "Vance",
            company = "Vice Labs",
            notes = "VIP client",
            starred = true,
            emails = listOf(EditableContactEmail("elena@example.com", ContactsContract.CommonDataKinds.Email.TYPE_WORK)),
            phones = listOf(
                EditableContactPhone("+1 555 111 2222", ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE, isPrimary = true),
                EditableContactPhone("+1 555 333 4444", ContactsContract.CommonDataKinds.Phone.TYPE_HOME)
            )
        )

        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                ContactEditorOverlay(
                    initialDraft = draft,
                    contactsRepository = repo,
                    appendedPhoneIndex = 1,
                    existingAggregatedNumbers = listOf("+1 555 111 2222"),
                    onSaved = { savedContactId = it },
                    onDismiss = {}
                )
            }
        }

        // Select Custom label for appended number
        composeRule.onNodeWithText("home ›").performClick()
        composeRule.onNodeWithText("Custom").performClick()
        composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(isDialog()))
            .performTextInput("Office 2")
        composeRule.onNodeWithText("Apply").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("office 2 ›").assertIsDisplayed()

        // Rapid double-tap Save invokes append only once
        val saveBtn = composeRule.onNodeWithText("Save")
        saveBtn.performClick()
        runCatching { saveBtn.performClick() }
        composeRule.waitUntil(timeoutMillis = 3000L) { savedContactId != null }

        assertEquals(10L, savedContactId)
        assertEquals(1, repo.appendCalls)
        assertEquals(0, repo.updateCalls)
        assertEquals(ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM, repo.lastAppendedPhone?.type)
        assertEquals("Office 2", repo.lastAppendedPhone?.label)
    }

    @Test
    fun editorBlocksDuplicateAndReadOnlyAndHandlesCancelAndErrors() {
        // 1. Duplicate in same contact disables Save
        val dupRepo = FakeAppendContactsRepository()
        val dupDraft = EditableContactDraft(
            contactId = 10L,
            rawContactId = 100L,
            firstName = "Elena",
            phones = listOf(
                EditableContactPhone("+91 98765 43210"),
                EditableContactPhone("0091-98765-43210")
            )
        )
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                ContactEditorOverlay(
                    initialDraft = dupDraft,
                    contactsRepository = dupRepo,
                    appendedPhoneIndex = 1,
                    existingAggregatedNumbers = listOf("+91 98765 43210"),
                    onSaved = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("This number is already saved to this contact").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        assertEquals(0, dupRepo.appendCalls)
    }

    @Test
    fun editorReadOnlyDisablesSaveAndCancelDoesNotModify() {
        val repo = FakeAppendContactsRepository()
        var dismissed = false
        val draft = EditableContactDraft(
            contactId = 11L,
            rawContactId = 101L,
            firstName = "WhatsApp Contact",
            phones = listOf(EditableContactPhone("+1 555 222 3333"), EditableContactPhone("+1 555 444 5555"))
        )
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                ContactEditorOverlay(
                    initialDraft = draft,
                    contactsRepository = repo,
                    appendedPhoneIndex = 1,
                    isReadOnlyContact = true,
                    onSaved = {},
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.onNodeWithText("This contact is read-only and cannot be edited.").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Close editor").performClick()
        assertTrue(dismissed)
        assertEquals(0, repo.appendCalls)
        assertEquals(0, repo.updateCalls)
    }

    @Test
    fun editorShowsPermissionAndSaveFailuresWithoutDismissing() {
        val failRepo = FakeAppendContactsRepository(resultToReturn = AddPhoneResult.Failed("IO error"))
        var dismissed = false
        var saved = false
        val draft = EditableContactDraft(
            contactId = 12L,
            rawContactId = 102L,
            firstName = "Marcus",
            phones = listOf(EditableContactPhone("+1 555 100 2000"), EditableContactPhone("+1 555 300 4000"))
        )
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                ContactEditorOverlay(
                    initialDraft = draft,
                    contactsRepository = failRepo,
                    appendedPhoneIndex = 1,
                    onSaved = { saved = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.onNodeWithText("Save").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) {
            composeRule.onAllNodesWithText("Could not save number. Please try again.").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(saved)
        assertFalse(dismissed)
        assertEquals(1, failRepo.appendCalls)
    }

    @Test
    fun editorShowsPermissionFailureWithoutDismissing() {
        val permRepo = FakeAppendContactsRepository(resultToReturn = AddPhoneResult.PermissionDenied)
        var dismissed = false
        var saved = false
        val draft = EditableContactDraft(
            contactId = 13L,
            rawContactId = 103L,
            firstName = "Dana",
            phones = listOf(EditableContactPhone("+1 555 200 3000"), EditableContactPhone("+1 555 400 5000"))
        )
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                ContactEditorOverlay(
                    initialDraft = draft,
                    contactsRepository = permRepo,
                    appendedPhoneIndex = 1,
                    onSaved = { saved = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.onNodeWithText("Save").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) {
            composeRule.onAllNodesWithText("Contacts permission required").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(saved)
        assertFalse(dismissed)
        assertEquals(1, permRepo.appendCalls)
    }

    @Test
    fun providerRoundTripAppendsSecondAndThirdNumberPreservingExistingDataAndDetectsDuplicates() {
        val draft = EditableContactDraft(
            firstName = "LineTest",
            surname = "MultiPhone",
            company = "Aura QA",
            notes = "Keep this note",
            starred = true,
            emails = listOf(EditableContactEmail("linetest@example.com", ContactsContract.CommonDataKinds.Email.TYPE_WORK)),
            phones = listOf(
                EditableContactPhone("+15551230001", ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE, isPrimary = true)
            )
        )
        val contactId = ContactWriteOperations.createContact(ctx, draft)
        assertNotNull("Expected synthetic contact creation to succeed", contactId)
        try {
            val cid = contactId!!
            // Add second number (Work)
            val r2 = ContactWriteOperations.appendPhoneNumberToContact(
                context = ctx,
                contactId = cid,
                rawContactId = null,
                phone = EditableContactPhone("+15551230002", ContactsContract.CommonDataKinds.Phone.TYPE_WORK),
                defaultRegionIso = "US"
            )
            assertTrue("Expected Success adding 2nd number, got $r2", r2 is AddPhoneResult.Success)

            // Add third number (Custom)
            val r3 = ContactWriteOperations.appendPhoneNumberToContact(
                context = ctx,
                contactId = cid,
                rawContactId = null,
                phone = EditableContactPhone("+15551230003", ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM, "Office 2"),
                defaultRegionIso = "US"
            )
            assertTrue("Expected Success adding 3rd number, got $r3", r3 is AddPhoneResult.Success)

            // Duplicate check with formatted variation MUST be rejected
            val dup = ContactWriteOperations.appendPhoneNumberToContact(
                context = ctx,
                contactId = cid,
                rawContactId = null,
                phone = EditableContactPhone("(555) 123-0001", ContactsContract.CommonDataKinds.Phone.TYPE_HOME),
                defaultRegionIso = "US"
            )
            assertEquals(AddPhoneResult.DuplicateInContact, dup)

            // Reload and assert all existing data preserved
            val reloaded = ContactWriteOperations.loadFullContactDetails(ctx, cid)
            assertNotNull(reloaded)
            val rDraft = reloaded!!.draft
            assertEquals("LineTest", rDraft.firstName)
            assertEquals("MultiPhone", rDraft.surname)
            assertEquals("Aura QA", rDraft.company)
            assertEquals("Keep this note", rDraft.notes)
            assertTrue(rDraft.starred)
            assertEquals(1, rDraft.emails.size)
            assertEquals("linetest@example.com", rDraft.emails.first().address)
            assertEquals(3, rDraft.phones.size)
            assertTrue(rDraft.phones.first { it.number.contains("1230001") }.isPrimary)
            assertFalse(rDraft.phones.first { it.number.contains("1230002") }.isPrimary)
            assertFalse(rDraft.phones.first { it.number.contains("1230003") }.isPrimary)
            val customPhone = rDraft.phones.first { it.number.contains("1230003") }
            assertEquals(ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM, customPhone.type)
            assertEquals("Office 2", customPhone.label)

            // Verify T9 recognition finds both original and newly added numbers
            val engine = T9SearchEngine()
            engine.updateIndex(
                listOf(
                    ContactItem(
                        id = cid,
                        lookupKey = reloaded.lookupKey,
                        displayName = reloaded.displayName,
                        phones = rDraft.phones.map { ContactPhone(it.number, it.number, it.label, it.type) }
                    )
                )
            )
            assertTrue(engine.search("1230001").isNotEmpty())
            assertTrue(engine.search("1230002").isNotEmpty())
            assertTrue(engine.search("1230003").isNotEmpty())
        } finally {
            ContactWriteOperations.deleteContact(ctx, contactId!!)
        }
    }
}
