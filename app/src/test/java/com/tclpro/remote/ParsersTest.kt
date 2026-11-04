package com.tclpro.remote

import org.junit.Assert.*
import org.junit.Test

class ParsersTest {
    private val audio = """
        - STREAM_MUSIC:
           Muted: false
           Min: 0
           Max: 100
           streamVolume:22
           Current: 2 (speaker): 47, 80 (bt_a2dp): 22
           Devices: bt_a2dp
    """.trimIndent()

    @Test fun volumeUsesStreamVolumeInsteadOfSpeakerLevel() {
        assertEquals(VolumeInfo(22, 100, false), parseVolume(audio))
        assertEquals(VolumeInfo(22, 100, true), parseVolume(audio.replace("false", "true")))
    }

    @Test fun volumeRejectsMissingOrInvalidNumbers() {
        listOf("", "Max: 100", "streamVolume:22", "Max: nope streamVolume:22",
            "Max: 100 streamVolume:nope", "Max: 999999999999 streamVolume:22").forEach {
            assertNull(it, parseVolume(it))
        }
        assertEquals(VolumeInfo(0, 0, false), parseVolume("Max: 0 streamVolume:0"))
    }

    @Test fun percentHandlesZeroMaximumAndClamps() {
        assertEquals(22f, VolumeInfo(22, 100, false).percent, 0f)
        assertEquals(50f, VolumeInfo(1, 2, true).percent, 0f)
        assertEquals(0f, VolumeInfo(10, 0, false).percent, 0f)
        assertEquals(0f, VolumeInfo(10, -1, false).percent, 0f)
        assertEquals(0f, VolumeInfo(-1, 100, false).percent, 0f)
        assertEquals(100f, VolumeInfo(101, 100, false).percent, 0f)
    }

    @Test fun parsesRealFocusAndRejectsMissingWindow() {
        assertEquals("com.tcl.tv", parseFocusPkg("  mCurrentFocus=Window{d6be837 u0 com.tcl.tv/com.tcl.tv.TVActivity}"))
        assertEquals("com.example", parseFocusPkg(" mCurrentFocus=Window{123 u0 com.example/.MainActivity}"))
        listOf("", "mCurrentFocus=null", "mCurrentFocus=Window{123 u0 com.tcl.tv}").forEach {
            assertNull(parseFocusPkg(it))
        }
    }

    @Test fun componentsTrimDeduplicateAndIgnoreHeaders() {
        assertEquals(setOf("com.tcl.tv", "com.example"), parseComponents("""
            3 activities found:
              com.tcl.tv/com.tcl.tv.TVActivity
            com.example/.MainActivity
            com.example/.OtherActivity
            invalid
            com.bad/Activity extra
        """.trimIndent()))
        assertTrue(parseComponents("").isEmpty())
    }

    @Test fun sliderReadsFocusedBarAndNearbyLabelAndPercentage() {
        val xml = """<hierarchy><node class="android.widget.SeekBar" focused="true" text=""/><node text="Volumen"/><node text="30%"/></hierarchy>"""
        assertEquals(SliderNode("android.widget.SeekBar", "Volumen", "30%"), parseFocusedSlider(xml))
    }

    @Test fun sliderFindsDescendantAndContentDescription() {
        val xml = """<node class="Layout" focused="true" text="Brillo"><node class="CustomSlider" content-desc="-2.5"/></node>"""
        assertEquals(SliderNode("CustomSlider", "Brillo", "-2.5"), parseFocusedSlider(xml))
        assertEquals(SliderNode("android.widget.ProgressBar", "", null),
            parseFocusedSlider("""<node class="android.widget.ProgressBar" focused="true"/>"""))
    }

    @Test fun sliderReturnsNullWithoutFocusOrBar() {
        listOf("", "<hierarchy/>", """<node class="SeekBar" focused="false"/>""",
            """<node class="TextView" focused="true" text="Hola"/>""").forEach {
            assertNull(parseFocusedSlider(it))
        }
    }
}
