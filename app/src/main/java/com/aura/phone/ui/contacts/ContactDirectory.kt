package com.aura.phone.ui.contacts

import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.settings.ContactOrderMode
import com.aura.phone.core.settings.ShortNameMode
import java.text.Collator
import java.util.Locale

/** Derived from one immutable provider emission and shared by both root destinations. */
class ContactDirectory internal constructor(internal val contacts: List<ContactItem>) {
    internal val sections = ContactsSectionIndex.build(contacts, starredCount = 0, favoritesItemCount = 2)
    internal val favorites = contacts.filter { it.isStarred }.distinctBy { it.id to it.lookupKey }
    internal val phoneIndex = indexContactPhones(contacts)

    internal companion object {
        val Empty = ContactDirectory(emptyList())
    }
}

internal fun indexContactPhones(contacts: List<ContactItem>): Map<String, ContactItem> {
    val map = HashMap<String, ContactItem>(contacts.size * 2)
    contacts.forEach { contact ->
        contact.phones.forEach { phone ->
            val digits = phone.normalizedNumber.ifBlank { phone.number }.filter { it.isDigit() }
            if (digits.length >= 10) map[digits.takeLast(10)] = contact
            else if (digits.isNotEmpty()) map[digits] = contact
            if (phone.number.isNotBlank()) map[phone.number.trim()] = contact
        }
    }
    return map
}

private fun splitNameParts(rawName: String): Pair<String, String> {
    val parts = rawName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "" to ""
        parts.size == 1 -> parts.first() to ""
        else -> parts.dropLast(1).joinToString(" ") to parts.last()
    }
}

internal fun formatContactDisplayName(
    rawName: String,
    displayOrder: ContactOrderMode = ContactOrderMode.FIRST_LAST,
    shortNameMode: ShortNameMode = ShortNameMode.FULL
): String {
    val trimmed = rawName.trim()
    if (trimmed.isBlank() || trimmed == "Unnamed") return trimmed.ifBlank { "Unnamed" }
    val (first, last) = splitNameParts(trimmed)
    return when (shortNameMode) {
        ShortNameMode.FIRST_ONLY -> first.ifBlank { trimmed }
        ShortNameMode.LAST_ONLY -> last.ifBlank { first }.ifBlank { trimmed }
        ShortNameMode.INITIALS -> if (last.isNotBlank()) "${first.ifBlank { trimmed }} ${last.first()}." else trimmed
        ShortNameMode.FULL -> when (displayOrder) {
            ContactOrderMode.FIRST_LAST -> trimmed
            ContactOrderMode.LAST_FIRST -> if (last.isNotBlank()) "$last, $first" else trimmed
        }
    }
}

internal fun sortDirectoryContacts(
    contacts: List<ContactItem>,
    sortOrder: ContactOrderMode = ContactOrderMode.FIRST_LAST,
    displayOrder: ContactOrderMode = ContactOrderMode.FIRST_LAST,
    shortNameMode: ShortNameMode = ShortNameMode.FULL
): List<ContactItem> {
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    val formatted = if (displayOrder == ContactOrderMode.FIRST_LAST && shortNameMode == ShortNameMode.FULL) {
        contacts
    } else {
        contacts.map { c ->
            c.copy(displayName = formatContactDisplayName(c.displayName, displayOrder, shortNameMode))
        }
    }
    return formatted.sortedWith { a, b ->
        when {
            a.displayName == "Unnamed" && b.displayName != "Unnamed" -> 1
            b.displayName == "Unnamed" && a.displayName != "Unnamed" -> -1
            else -> {
                val keyA = if (sortOrder == ContactOrderMode.LAST_FIRST) {
                    val (f, l) = splitNameParts(a.displayName.replace(",", ""))
                    if (l.isNotBlank()) "$l $f" else a.displayName
                } else a.displayName
                val keyB = if (sortOrder == ContactOrderMode.LAST_FIRST) {
                    val (f, l) = splitNameParts(b.displayName.replace(",", ""))
                    if (l.isNotBlank()) "$l $f" else b.displayName
                } else b.displayName
                collator.compare(keyA, keyB)
            }
        }
    }
}
