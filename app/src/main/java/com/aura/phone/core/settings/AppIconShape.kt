package com.aura.phone.core.settings

enum class AppIconShape(val label: String, internal val suffix: String) {
    SYSTEM_DEFAULT("System default", ""),
    CIRCLE("Circle", "Circle"),
    ROUNDED_SQUARE("Rounded square", "RoundedSquare"),
    SQUIRCLE("Squircle", "Squircle"),
    TEARDROP("Teardrop", "Teardrop"),
    HEXAGON("Hexagon", "Hexagon"),
    ROUNDED_HEXAGON("Rounded hexagon", "RoundedHexagon");

    companion object {
        fun fromPersisted(value: String?): AppIconShape =
            entries.firstOrNull { it.name == value } ?: SYSTEM_DEFAULT
    }
}
