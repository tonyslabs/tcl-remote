package com.tclpro.remote

import org.junit.Assert.*
import org.junit.Test

class MediaTest {
    private val bluetooth = """
              package=com.android.bluetooth
              active=false
              state=PlaybackState {state=7, position=0, buffered position=0, speed=0.0, updated=41668, actions=0, custom actions=[], active item id=-1, error=Audio Bluetooth desconectado}
              metadata: null
    """.trimIndent()
    private val youtube = """
              package=com.google.android.youtube.tv
              active=true
              state=PlaybackState {state=3, position=65000, buffered position=99000, speed=1.0, updated=100000, actions=0}
              metadata: size=4, description=Mi video, Canal, null
    """.trimIndent()

    // Bug: num() excluye coincidencias precedidas por un espacio. En dumps reales,
    // ", position=", ", speed=" y ", updated=" terminan usando sus valores por defecto.
    @Test fun parsesRealSessionsAndIgnoresBufferedPosition() {
        val sessions = parseMediaSessions("$bluetooth\n$youtube")
        assertEquals(2, sessions.size)
        assertEquals(MediaInfo("com.android.bluetooth", false, 7, 0, 0f, 41668, null), sessions[0])
        val video = sessions[1]
        assertEquals("com.google.android.youtube.tv", video.pkg)
        assertTrue(video.active)
        assertTrue(video.playing)
        assertEquals(65000L, video.positionMs)
        assertEquals(1f, video.speed, 0f)
        assertEquals(100000L, video.updatedMs)
        assertEquals(video, pickMedia(sessions))
    }

    // Bug: MediaInfo se agrega al leer state; metadata posterior no actualiza su título.
    @Test fun metadataFollowingPlaybackStateKeepsTitle() {
        assertEquals("Mi video", parseMediaSessions(youtube).single().title)
    }

    @Test fun realSessionsPreservePackagesActivityAndPlaybackState() {
        val sessions = parseMediaSessions("$bluetooth\n$youtube")
        assertEquals(2, sessions.size)
        assertEquals("com.android.bluetooth", sessions[0].pkg)
        assertFalse(sessions[0].active)
        assertEquals(7, sessions[0].state)
        assertNull(sessions[0].title)
        assertEquals("com.google.android.youtube.tv", sessions[1].pkg)
        assertTrue(sessions[1].active)
        assertEquals(3, sessions[1].state)
        assertSame(sessions[1], pickMedia(sessions))
    }

    @Test fun handlesMetadataBeforeStateAndResetsBetweenPackages() {
        val dump = """
            package=com.example
            active=true
            metadata: size=4, description=Mi video, Canal, null
            state=PlaybackState {state=2, position=45, speed=0.0, updated=10}
            package=com.other
            state=PlaybackState {state=6}
        """.trimIndent()
        val sessions = parseMediaSessions(dump)
        assertEquals("Mi video", sessions[0].title)
        assertEquals(MediaInfo("com.other", false, 6, 0, 0f, 0, null), sessions[1])
    }

    @Test fun emptyAndIncompleteSessions() {
        listOf("", "package=com.example", "state=PlaybackState {state=3}",
            "package=com.example\nstate=PlaybackState {position=12}",
            "package=com.example\nstate=PlaybackState {state=oops}").forEach {
            assertTrue(it, parseMediaSessions(it).isEmpty())
        }
        assertEquals(MediaInfo("com.example", false, 3, 0, 0f, 0, null),
            parseMediaSessions("package=com.example\nstate=PlaybackState {state=3, buffered position=50}").single())
    }

    @Test fun nullAndBlankMetadataHaveNoTitle() {
        listOf("null", "size=1, description=null", "size=1, description=").forEach {
            assertNull(parseMediaSessions("package=com.example\nmetadata: $it\nstate=PlaybackState {state=2}").single().title)
        }
    }

    private fun media(state: Int, pkg: String = "com.example") =
        MediaInfo(pkg, true, state, 65000, 1f, 100000, null)

    @Test fun pickMediaAcceptsPausedPlayingAndBufferingAndSkipsBluetooth() {
        for (state in listOf(2, 3, 6)) {
            val wanted = media(state)
            assertEquals(wanted, pickMedia(listOf(media(3, "com.android.bluetooth"), media(7), wanted)))
        }
        assertNull(pickMedia(emptyList()))
        assertNull(pickMedia(listOf(media(0), media(1), media(7), media(3, "com.android.bluetooth"))))
        val first = media(2)
        assertSame(first, pickMedia(listOf(first, media(3, "com.other"))))
    }

    @Test fun positionExtrapolatesOnlyPlayingAndNeverUsesNegativeElapsedTime() {
        val playing = media(3)
        assertEquals(67000L, playing.positionAt(102000))
        assertEquals(65000L, playing.positionAt(99000))
        assertEquals(65000L, playing.positionAt(100000))
        assertEquals(66000L, playing.copy(speed = 0.5f).positionAt(102000))
        assertEquals(65000L, playing.copy(speed = 0f).positionAt(102000))
        for (state in listOf(2, 6, 7)) {
            assertFalse(media(state).playing)
            assertEquals(65000L, media(state).positionAt(102000))
        }
    }
}
