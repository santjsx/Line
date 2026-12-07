package com.aura.phone.core.settings

import android.content.Context
import android.content.SharedPreferences
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.ContactPhone
import com.aura.phone.ui.contacts.formatContactDisplayName
import com.aura.phone.ui.contacts.sortDirectoryContacts
import com.aura.phone.ui.favorites.sortFavoritesByPersistedOrder
import com.aura.phone.ui.recents.formatReferenceRecentTime
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

class ReferenceRedesignUnitTest {

    private val context: Context = mockk(relaxed = true)
    private val prefs: SharedPreferences = mockk(relaxed = true)
    private val editor: SharedPreferences.Editor = mockk(relaxed = true)
    private val memory = mutableMapOf<String, Any?>()

    private lateinit var repository: LocalSettingsRepository

    @Before
    fun setUp() {
        memory.clear()
        every { prefs.edit() } returns editor
        every { editor.putBoolean(any(), any()) } answers {
            memory[args[0] as String] = args[1]
            editor
        }
        every { editor.putString(any(), any()) } answers {
            val k = args[0] as String
            val v = args[1] as? String
            if (v != null) memory[k] = v else memory.remove(k)
            editor
        }
        every { editor.putLong(any(), any()) } answers {
            memory[args[0] as String] = args[1]
            editor
        }
        every { editor.remove(any()) } answers {
            memory.remove(args[0] as String)
            editor
        }
        every { editor.apply() } returns Unit
        every { prefs.getBoolean(any(), any()) } answers { (memory[args[0] as String] as? Boolean) ?: (args[1] as Boolean) }
        every { prefs.getString(any(), any()) } answers { (memory[args[0] as String] as? String) ?: (args[1] as? String) }
        every { prefs.getLong(any(), any()) } answers { (memory[args[0] as String] as? Long) ?: (args[1] as Long) }
        every { prefs.contains(any()) } answers { memory.containsKey(args[0] as String) }

        repository = LocalSettingsRepository(context, prefs)
    }

    @Test
    fun `new layout and contact directory settings persist across instances`() = runTest {
        val defaults = repository.settings.first()
        assertEquals(RecentsLayoutMode.CLASSIC, defaults.recentsLayoutMode)
        assertTrue(defaults.showContactPhotos)
        assertEquals(ContactOrderMode.FIRST_LAST, defaults.contactSortOrder)
        assertEquals(ContactOrderMode.FIRST_LAST, defaults.contactDisplayOrder)
        assertEquals(ShortNameMode.FULL, defaults.shortNameMode)
        assertNull(defaults.myInfoContactId)
        assertEquals(ShareNamePhotoMode.CONTACTS_ONLY, defaults.shareNamePhotoMode)

        repository.setRecentsLayoutMode(RecentsLayoutMode.UNIFIED)
        repository.setShowContactPhotos(false)
        repository.setContactSortOrder(ContactOrderMode.LAST_FIRST)
        repository.setContactDisplayOrder(ContactOrderMode.LAST_FIRST)
        repository.setShortNameMode(ShortNameMode.INITIALS)
        repository.setMyInfoContactId(42L)
        repository.setShareNamePhotoMode(ShareNamePhotoMode.ALWAYS_ASK)

        val reloaded = LocalSettingsRepository(context, prefs).settings.first()
        assertEquals(RecentsLayoutMode.UNIFIED, reloaded.recentsLayoutMode)
        assertFalse(reloaded.showContactPhotos)
        assertEquals(ContactOrderMode.LAST_FIRST, reloaded.contactSortOrder)
        assertEquals(ContactOrderMode.LAST_FIRST, reloaded.contactDisplayOrder)
        assertEquals(ShortNameMode.INITIALS, reloaded.shortNameMode)
        assertEquals(42L, reloaded.myInfoContactId)
        assertEquals(ShareNamePhotoMode.ALWAYS_ASK, reloaded.shareNamePhotoMode)
    }

    @Test
    fun `sortFavoritesByPersistedOrder honors custom drag order and appends new stars`() {
        val a = ContactItem(1L, "k1", "Alice", isStarred = true)
        val b = ContactItem(2L, "k2", "Bob", isStarred = true)
        val c = ContactItem(3L, "k3", "Cara", isStarred = true)
        val sorted = sortFavoritesByPersistedOrder(listOf(a, b, c), listOf(3L, 1L))
        assertEquals(listOf(3L, 1L, 2L), sorted.map { it.id })
    }

    @Test
    fun `sortDirectoryContacts and formatContactDisplayName respect Sort Display and ShortName modes`() {
        val contacts = listOf(
            ContactItem(1L, "k1", "Zoe Alvarez", phones = listOf(ContactPhone("5551", "5551"))),
            ContactItem(2L, "k2", "Adam Zimmerman", phones = listOf(ContactPhone("5552", "5552"))),
            ContactItem(3L, "k3", "Unnamed")
        )
        val sortedByLast = sortDirectoryContacts(
            contacts = contacts,
            sortOrder = ContactOrderMode.LAST_FIRST,
            displayOrder = ContactOrderMode.FIRST_LAST,
            shortNameMode = ShortNameMode.FULL
        )
        assertEquals(listOf("Zoe Alvarez", "Adam Zimmerman", "Unnamed"), sortedByLast.map { it.displayName })

        assertEquals("Alvarez, Zoe", formatContactDisplayName("Zoe Alvarez", ContactOrderMode.LAST_FIRST, ShortNameMode.FULL))
        assertEquals("Zoe", formatContactDisplayName("Zoe Alvarez", ContactOrderMode.FIRST_LAST, ShortNameMode.FIRST_ONLY))
        assertEquals("Alvarez", formatContactDisplayName("Zoe Alvarez", ContactOrderMode.FIRST_LAST, ShortNameMode.LAST_ONLY))
        assertEquals("Zoe A.", formatContactDisplayName("Zoe Alvarez", ContactOrderMode.FIRST_LAST, ShortNameMode.INITIALS))
    }

    @Test
    fun `formatReferenceRecentTime formats today yesterday and older dates accurately`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 18, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sameDay = (nowCal.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 10) }.timeInMillis
        val yesterday = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        val older = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -5) }.timeInMillis

        val todayText = formatReferenceRecentTime(sameDay, nowCal.timeInMillis)
        assertTrue(todayText.contains("10:30"))
        assertEquals("Yesterday", formatReferenceRecentTime(yesterday, nowCal.timeInMillis))
        val olderText = formatReferenceRecentTime(older, nowCal.timeInMillis)
        assertTrue(olderText.contains("13"))
    }
}
