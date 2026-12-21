package com.aura.phone.ui

import com.aura.phone.R

/** Include the three alternate glyphs that only ship in the debug icon gallery. */
internal fun signatureIconCatalog(): List<Pair<String, Int>> {
    val alternates = mapOf(
        "ic_line_call_end" to R.drawable.ic_line_call_end,
        "ic_line_more_horiz" to R.drawable.ic_line_more_horiz,
        "ic_line_record" to R.drawable.ic_line_record
    )
    return R.drawable::class.java.fields
        .filter { it.name.startsWith("ic_line_") }
        .sortedBy { it.name }
        .map { field -> field.name to (alternates[field.name] ?: field.getInt(null)) }
}
