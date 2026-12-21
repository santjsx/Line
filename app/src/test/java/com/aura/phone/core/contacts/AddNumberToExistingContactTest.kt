package com.aura.phone.core.contacts

import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.ContactPhone
import com.aura.phone.ui.contacts.filterContactsForNumberPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddNumberToExistingContactTest {

    @Test
    fun validateNumberForSaveRejectsEmptyPrivateAndInvalidInputs() {
        listOf(
            "",
            "   ",
            "Private",
            "Unknown",
            "Restricted",
            "Withheld",
            "Anonymous",
            "-1",
            "-2",
            "-3",
            "abc",
            "12",
            "1",
            "*#06#",
            "12345678901234567"
        ).forEach { input ->
            assertNull("Expected invalid for '$input'", ContactWriteOperations.validateNumberForSave(input, "US"))
        }

        assertNotNull(ContactWriteOperations.validateNumberForSave("+1 (555) 234-5678", "US"))
        assertNotNull(ContactWriteOperations.validateNumberForSave("9876543210", "IN"))
        assertNotNull(ContactWriteOperations.validateNumberForSave("+44 20 7946 0958", "GB"))
        assertNotNull(ContactWriteOperations.validateNumberForSave("+1 (555) 234-5678,123", "US"))
    }

    @Test
    fun duplicateDetectionHandlesFormattingAndInternationalVariationsWithoutSuffixCollisions() {
        // US formatting variations match
        assertTrue(ContactWriteOperations.findDuplicateNumberInContact(listOf("+1 (555) 234-5678"), "5552345678", "US"))
        assertTrue(ContactWriteOperations.findDuplicateNumberInContact(listOf("1-555-234-5678"), "(555) 234 5678", "US"))

        // India formatting & Unicode digits match
        assertTrue(ContactWriteOperations.findDuplicateNumberInContact(listOf("+91 98765 43210"), "09876543210", "IN"))
        assertTrue(ContactWriteOperations.findDuplicateNumberInContact(listOf("98765-43210"), "+९१ ९८७६५ ४३२१०", "IN"))

        // 00 international prefix matches + prefix
        assertTrue(ContactWriteOperations.findDuplicateNumberInContact(listOf("+44 7911 123456"), "00447911123456", "GB"))

        // Same trailing 10 digits across different country codes MUST NOT match
        assertFalse(ContactWriteOperations.findDuplicateNumberInContact(listOf("+15552345678"), "+445552345678", "US"))
        assertFalse(ContactWriteOperations.findDuplicateNumberInContact(listOf("+15552345678"), "+915552345678", "US"))
        assertFalse(ContactWriteOperations.findDuplicateNumberInContact(listOf("+15552345678"), "2345678", "US"))
    }

    @Test
    fun findOtherContactWithNumberDetectsCrossContactMatchAndExcludesTarget() {
        val alice = ContactItem(
            id = 1L,
            lookupKey = "alice",
            displayName = "Alice",
            phones = listOf(ContactPhone("+1 (555) 234-5678", "+15552345678", "Mobile", 2))
        )
        val bob = ContactItem(
            id = 2L,
            lookupKey = "bob",
            displayName = "Bob",
            phones = listOf(ContactPhone("+44 555 234 5678", "+445552345678", "Work", 3))
        )
        val all = listOf(alice, bob)

        assertEquals(
            alice,
            ContactWriteOperations.findOtherContactWithNumber(all, "5552345678", excludeContactId = 2L, defaultRegionIso = "US")
        )
        assertNull(
            ContactWriteOperations.findOtherContactWithNumber(all, "5552345678", excludeContactId = 1L, defaultRegionIso = "US")
        )
        // Different country code with identical last 10 digits does not match Alice
        assertNull(
            ContactWriteOperations.findOtherContactWithNumber(all, "+91 5552345678", excludeContactId = 99L, defaultRegionIso = "US")
        )
    }

    @Test
    fun selectWritableRawContactSkipsReadOnlyDeletedAndPrefersNonMessagingAccount() {
        val whatsapp = RawContactRecord(1L, "wa", "com.whatsapp", isReadOnly = false)
        val googleReadOnly = RawContactRecord(2L, "a@gmail.com", "com.google", isReadOnly = true)
        val googleWritable = RawContactRecord(3L, "a@gmail.com", "com.google", isReadOnly = false)
        val deletedLocal = RawContactRecord(4L, "", "", isReadOnly = false, deleted = true)
        val local = RawContactRecord(5L, "", "", isReadOnly = false)
        val uploadable = setOf("com.google")

        assertEquals(
            googleWritable,
            ContactWriteOperations.selectWritableRawContact(
                listOf(whatsapp, googleReadOnly, deletedLocal, googleWritable),
                uploadable
            )
        )
        assertEquals(
            local,
            ContactWriteOperations.selectWritableRawContact(listOf(whatsapp, local), uploadable)
        )
        assertNull(
            ContactWriteOperations.selectWritableRawContact(listOf(googleReadOnly, deletedLocal), uploadable)
        )
    }

    @Test
    fun filterContactsForNumberPickerSearchesByNameAndFormattedNumber() {
        val contacts = listOf(
            ContactItem(1L, "k1", "José García", phones = listOf(ContactPhone("+1 (555) 111-2222", "+15551112222"))),
            ContactItem(2L, "k2", "Elena Vance", phones = listOf(ContactPhone("+91 98765 43210", "+919876543210")))
        )

        assertEquals(2, filterContactsForNumberPicker(contacts, "").size)
        assertEquals(listOf(contacts[0]), filterContactsForNumberPicker(contacts, "jose"))
        assertEquals(listOf(contacts[0]), filterContactsForNumberPicker(contacts, "1112222"))
        assertEquals(listOf(contacts[1]), filterContactsForNumberPicker(contacts, "98765432"))
        assertTrue(filterContactsForNumberPicker(contacts, "nonexistent").isEmpty())
    }
}
