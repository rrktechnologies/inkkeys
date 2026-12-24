package com.atollixglobal.inkkeys.ime

/**
 * Tiny offline emoji dictionary. Type a word, the matching emoji appears
 * in the suggestion strip. No network, no tracking — a plain map.
 */
object EmojiDict {
    private val map: Map<String, String> = linkedMapOf(
        "love" to "❤️", "heart" to "❤️", "happy" to "😊", "smile" to "😊",
        "laugh" to "😂", "funny" to "😂", "sad" to "😢", "cry" to "😢",
        "angry" to "😠", "wow" to "😮", "cool" to "😎", "sleep" to "😴",
        "think" to "🤔", "fire" to "🔥", "star" to "⭐", "moon" to "🌙",
        "sun" to "☀️", "rain" to "🌧️", "flower" to "🌸", "rose" to "🌹",
        "cat" to "🐱", "dog" to "🐶", "bird" to "🐦", "fish" to "🐟",
        "india" to "🇮🇳", "music" to "🎵", "song" to "🎵", "book" to "📚",
        "coffee" to "☕", "tea" to "🍵", "food" to "🍲", "pizza" to "🍕",
        "cake" to "🎂", "birthday" to "🎂", "party" to "🎉", "gift" to "🎁",
        "thanks" to "🙏", "thank" to "🙏", "please" to "🙏", "ok" to "👍",
        "yes" to "👍", "no" to "👎", "good" to "👍", "great" to "🎉",
        "hello" to "👋", "hi" to "👋", "bye" to "👋", "morning" to "🌅",
        "night" to "🌙", "home" to "🏠", "work" to "💼", "money" to "💰",
        "phone" to "📱", "car" to "🚗", "train" to "🚆", "plane" to "✈️",
        "school" to "🏫", "study" to "📖", "write" to "✍️", "letter" to "✉️",
        "time" to "⏰", "clock" to "🕐", "bell" to "🔔", "key" to "🔑",
        "idea" to "💡", "light" to "💡", "water" to "💧", "tree" to "🌳",
        "cricket" to "🏏", "football" to "⚽", "game" to "🎮", "movie" to "🎬",
        "photo" to "📷", "camera" to "📷", "friend" to "🤝", "family" to "👨‍👩‍👧",
        "baby" to "👶", "king" to "👑", "queen" to "👑", "god" to "🙏",
        "temple" to "🛕", "pray" to "🙏", "peace" to "🕊️", "luck" to "🍀",
        "win" to "🏆", "winner" to "🏆", "best" to "🏆", "new" to "✨",
        "magic" to "✨", "dream" to "💭", "fly" to "🕊️", "fast" to "⚡",
    )

    /** Exact match first, then unique prefix matches (word length >= 3). */
    fun suggest(word: String): List<String> {
        val w = word.lowercase()
        if (w.length < 2) return emptyList()
        map[w]?.let { return listOf(it) }
        if (w.length < 3) return emptyList()
        return map.entries
            .filter { it.key.startsWith(w) }
            .map { it.value }
            .distinct()
            .take(3)
    }
}
