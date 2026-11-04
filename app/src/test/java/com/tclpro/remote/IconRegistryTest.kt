package com.tclpro.remote

import org.junit.Assert.*
import org.junit.Test

class IconRegistryTest {
    @Test fun migratesAllLegacyEmojiIncludingPlayVariants() {
        val expected = mapOf(
            "⭐" to "star", "🎬" to "movie", "▶️" to "play", "▶" to "play",
            "🎵" to "music", "🏠" to "home", "🌙" to "sleep", "🔊" to "volume_up",
            "🔇" to "volume_off", "📺" to "tv", "🎮" to "games", "⚡" to "bolt",
            "🔥" to "fire", "💡" to "bulb", "📡" to "cast", "🍿" to "theaters", "⏯" to "play",
        )
        for ((emoji, id) in expected) assertEquals(emoji, id, IconRegistry.migrate(emoji))
    }

    @Test fun migrationTrimsWhitespaceAndFallsBackForUnknownOrEmpty() {
        assertEquals("movie", IconRegistry.migrate(" \n🎬\t"))
        for (value in listOf("", "  ", "unknown", "🦄")) assertEquals("star", IconRegistry.migrate(value))
    }

    @Test fun unknownIdReturnsFallback() {
        assertEquals("star", IconRegistry.fallback.id)
        assertSame(IconRegistry.fallback, IconRegistry.get("does-not-exist"))
        assertSame(IconRegistry.fallback, IconRegistry.get(""))
    }
}
