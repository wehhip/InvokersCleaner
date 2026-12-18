package com.invokers.cleaner

enum class ActionVerdict {
    KEEP,       // Оставить
    MEMORIUM,   // Разобрать на Меморий (оптом)
    GOLD        // Продать за Золото (оптом)
}

data class ScannedRelic(
    val stars: Int,
    val rarity: String,
    val slotAndSet: String,
    val mainStatName: String,
    val isMainStatPercent: Boolean,
    val subStats: List<String>,
    val upgradeLevel: Int
)
