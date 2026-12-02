package com.example.nexora.data.prefs

enum class LanguageMode(
    val label: String,
    val nativeLabel: String,
    val speechLocaleTag: String
) {
    AUTO_DETECT("Auto Detect", "Auto (HI/EN)", "hi-IN"),
    HINDI("Hindi", "हिन्दी", "hi-IN"),
    ENGLISH("English", "English", "en-IN")
}
